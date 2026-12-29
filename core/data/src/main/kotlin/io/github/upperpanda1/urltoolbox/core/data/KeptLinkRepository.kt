package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock

/**
 * A link's item in the Library.
 *
 * @property verdict what was said about it when it was saved, or since.
 */
data class SavedLink(
    val itemId: Long,
    val verdict: Verdict?,
)

/** The links that were looked at and kept. They are library items like any other (data-model.md §2). */
interface KeptLinkRepository {
    /**
     * The library's item for exactly this link, whatever its kind; a kept link first, because nothing deletes that by
     * itself. A scan counts by its cleaned link, too. Follows every change; null when there is none.
     */
    fun saved(link: String): Flow<SavedLink?>

    /**
     * Keeps [link] as it is, or moves it to the top when it is there already.
     *
     * @param verdict what was said about it, also by a trace or a scanner, which can't be found out again offline.
     * @return null when the phone can't store it (it is full, say).
     */
    suspend fun keep(
        link: String,
        verdict: Verdict,
    ): SavedItem?

    /**
     * Something worse was found out about a link: its row says so, too, if it was kept or scanned. Never makes a
     * verdict better.
     */
    suspend fun warn(
        link: String,
        verdict: Verdict,
    )
}

class RoomKeptLinkRepository(
    private val items: LibraryItemDao,
    private val clock: Clock,
) : KeptLinkRepository {
    override fun saved(link: String): Flow<SavedLink?> =
        items
            .watchLink(link)
            .distinctUntilChanged()
            .map { item -> item?.let { SavedLink(it.id, Verdict.entries.firstOrNull { v -> v.name == it.verdict }) } }
            // Checking a link needs no Library, so one that can't be read must not end the app.
            .catch { if (it is SQLException) emit(null) else throw it }

    override suspend fun keep(
        link: String,
        verdict: Verdict,
    ): SavedItem? {
        val payload = PayloadParser.parse(link, BarcodeFormat.QR_CODE)
        val now = clock.millis()
        val item =
            LibraryItemEntity(
                kind = ItemKind.LINK.name,
                content = link,
                contentType = payload.type.name,
                // Only a link, or a text that is one, has been judged. An e-mail address or a phone number hasn't.
                verdict = verdict.name.takeIf { payload is Payload.Link || payload is Payload.Text },
                source = ItemSource.MANUAL.name,
                createdAt = now,
                updatedAt = now,
            )
        return try {
            items.recordLink(item).toSavedItem()
        } catch (_: SQLException) {
            null
        }
    }

    override suspend fun warn(
        link: String,
        verdict: Verdict,
    ) {
        val milder = Verdict.entries.filter { it < verdict }.map { it.name }
        try {
            items.warn(link, verdict.name, milder)
        } catch (_: SQLException) {
            // The warning is on the screen that asked for this. Only the row stays as it was.
        }
    }
}
