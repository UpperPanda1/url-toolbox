package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Clock

/**
 * A QR code to keep.
 *
 * @property text exactly what the code says.
 * @property verdict what the offline check said, when the text is a link.
 */
data class NewMadeCode(
    val text: String,
    val type: ContentType,
    val verdict: Verdict?,
    val look: QrLook,
)

/** The QR codes the person made. They are library items like any other (data-model.md §2). */
interface MadeCodeRepository {
    /**
     * Keeps [code], or updates the look of the one with the same text. Null when the phone can't store it (it is
     * full, say): the code is still on screen, so that is no reason for the app to stop.
     */
    suspend fun save(code: NewMadeCode): SavedItem?
}

class RoomMadeCodeRepository(
    private val items: LibraryItemDao,
    private val clock: Clock,
) : MadeCodeRepository {
    override suspend fun save(code: NewMadeCode): SavedItem? {
        val now = clock.millis()
        val item =
            LibraryItemEntity(
                kind = ItemKind.GENERATED.name,
                content = code.text,
                contentType = code.type.name,
                format = BarcodeFormat.QR_CODE.name,
                verdict = code.verdict?.name,
                source = ItemSource.GENERATOR.name,
                createdAt = now,
                updatedAt = now,
                styleJson = styleJsonOf(code.look),
            )
        return try {
            items.recordMadeCode(item).toSavedItem()
        } catch (_: SQLException) {
            null
        }
    }
}

internal fun styleJsonOf(look: QrLook): String = JsonObject(mapOf(LOOK to JsonPrimitive(look.name))).toString()

/** What a stored `styleJson` says; Classic when it says nothing this version understands. */
internal fun lookOf(styleJson: String?): QrLook {
    val name =
        try {
            ((styleJson?.let(Json::parseToJsonElement) as? JsonObject)?.get(LOOK) as? JsonPrimitive)?.content
        } catch (_: SerializationException) {
            null
        }
    return QrLook.entries.firstOrNull { it.name == name } ?: QrLook.CLASSIC
}

private const val LOOK = "look"
