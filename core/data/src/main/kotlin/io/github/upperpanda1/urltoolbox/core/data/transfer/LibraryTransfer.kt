package io.github.upperpanda1.urltoolbox.core.data.transfer

import android.database.SQLException
import androidx.room3.withReadTransaction
import io.github.upperpanda1.urltoolbox.core.data.lookOf
import io.github.upperpanda1.urltoolbox.core.database.FolderEntity
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.OrganisedItem
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant

/** @property passwords how many different Wi-Fi codes with a password are among the [items]. */
data class LibraryContents(
    val items: Int,
    val passwords: Int,
)

/** Takes the library out of the app as one file, and a file in (data-model.md §6). */
interface LibraryTransfer {
    /** How many items there are; follows every change. */
    val size: Flow<Int>

    /** What an export would hold now, for the question before it. */
    suspend fun contents(): LibraryContents

    /** The whole library as a file. Null when it can't be read, or is more than a file may hold ([MAX_FILE_BYTES]). */
    suspend fun export(): ByteArray?
}

class RoomLibraryTransfer(
    private val db: LibraryDatabase,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) : LibraryTransfer {
    private val items = db.items()

    override val size: Flow<Int> = items.watchCount()

    override suspend fun contents(): LibraryContents =
        withContext(dispatcher) {
            val wifi = items.contentsOf(ContentType.WIFI.name).map(PayloadParser::parse)
            LibraryContents(items.count(), passwords = wifi.count { !(it as? Payload.Wifi)?.password.isNullOrEmpty() })
        }

    override suspend fun export(): ByteArray? =
        withContext(dispatcher) {
            try {
                db.withReadTransaction { asFile() }.encode().takeIf { it.size <= MAX_FILE_BYTES }
            } catch (_: SQLException) {
                null
            }
        }

    private suspend fun asFile(): LibraryFile {
        val paths = db.folders().all().paths()
        return LibraryFile(
            app = APP,
            version = VERSION,
            exported = clock.instant().toString(),
            folders = paths.values.toList(),
            tags = db.tags().all().map { it.name },
            items = items.all().map { it.asFileItem(paths) },
        )
    }
}

/** Each folder's name, after the name of the folder it is in, if any. */
private fun List<FolderEntity>.paths(): Map<Long, List<String>> {
    val names = associate { it.id to it.name }
    return associate { it.id to listOfNotNull(names[it.parentId], it.name) }
}

private fun OrganisedItem.asFileItem(paths: Map<Long, List<String>>): FileItem {
    val isMade = item.kind == ItemKind.GENERATED.name
    return FileItem(
        kind = item.kind,
        content = item.content,
        // Every code made here is a QR code.
        format = item.format.takeUnless { isMade },
        source = item.source,
        name = item.title,
        color = item.colorLabel,
        folder = paths[item.folderId],
        tags = tags.map { it.name },
        scans = item.scanCount,
        created = Instant.ofEpochMilli(item.createdAt).toString(),
        last = Instant.ofEpochMilli(item.updatedAt).toString(),
        service = item.provider,
        longUrl = item.longUrl,
        ending = item.alias,
        look = if (isMade) lookOf(item.styleJson).name else null,
    )
}
