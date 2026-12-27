package io.github.upperpanda1.urltoolbox.core.data.transfer

import android.database.SQLException
import androidx.room3.withReadTransaction
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.data.cutoff
import io.github.upperpanda1.urltoolbox.core.data.lookOf
import io.github.upperpanda1.urltoolbox.core.data.nameKey
import io.github.upperpanda1.urltoolbox.core.data.stored
import io.github.upperpanda1.urltoolbox.core.database.FolderEntity
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.OrganisedItem
import io.github.upperpanda1.urltoolbox.core.database.TagEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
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

/** @property items how many are in it. */
class Export(
    val bytes: ByteArray,
    val items: Int,
)

/** Takes the library out of the app as one file, and a file in (data-model.md §6). */
interface LibraryTransfer {
    /** How many items there are; follows every change. */
    val size: Flow<Int>

    /** What an export would hold now, for the question before it. */
    suspend fun contents(): LibraryContents

    /** The whole library as a file. Null when it can't be read, or is more than a file may hold ([MAX_FILE_BYTES]). */
    suspend fun export(): Export?

    /** Looks at a file, which may be anything, and changes nothing. Checks every new link, so it can take a while. */
    suspend fun read(bytes: ByteArray): FileReading
}

/** What a chosen file turned out to be. */
sealed interface FileReading {
    /** @property about what [import] would do now. */
    class Ready(
        val about: ImportSummary,
        private val add: suspend () -> Imported?,
    ) : FileReading {
        /**
         * Adds what is in the file, all of it or nothing: null when the phone couldn't store it. Nothing that is here
         * is replaced or deleted. Counts again, because a scan may have come in since the file was read.
         */
        suspend fun import(): Imported? = add()
    }

    data object NotOurs : FileReading

    /** Ours, but cut off or changed. */
    data object Damaged : FileReading

    /** From a later version of the app, whose files this one doesn't understand. */
    data object Newer : FileReading

    data object TooBig : FileReading
}

/**
 * What there is in a file, and what of it would come in.
 *
 * @property total how many entries it has, whatever becomes of them.
 * @property completed how many are here already and get a name, colour, folder or tag from it.
 * @property expired scans that are left out because this phone keeps none older than [keptDays].
 * @property unreadable entries that are left out because they make no sense.
 */
data class ImportSummary(
    val exported: Instant?,
    val total: Int,
    val added: Int,
    val completed: Int = 0,
    val expired: Int = 0,
    val keptDays: Int? = null,
    val unreadable: Int = 0,
)

/** @property items how many are new or got something. */
data class Imported(
    val items: Int,
)

/** @param retention how long scans are kept; what is older isn't imported only to be deleted at the next start. */
class RoomLibraryTransfer(
    private val db: LibraryDatabase,
    private val readCode: ReadCode,
    private val retention: suspend () -> HistoryRetention,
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

    override suspend fun export(): Export? =
        withContext(dispatcher) {
            try {
                val file = db.withReadTransaction { asFile() }
                Export(file.encode(), file.items.size).takeIf { it.bytes.size <= MAX_FILE_BYTES }
            } catch (_: SQLException) {
                null
            }
        }

    override suspend fun read(bytes: ByteArray): FileReading =
        withContext(dispatcher) {
            when (val decoded = decode(bytes)) {
                is Decoded.Ours -> prepare(decoded.file)
                Decoded.NotOurs -> FileReading.NotOurs
                Decoded.Damaged -> FileReading.Damaged
                Decoded.Newer -> FileReading.Newer
                Decoded.TooBig -> FileReading.TooBig
            }
        }

    private suspend fun prepare(file: LibraryFile): FileReading.Ready {
        val now = clock.instant()
        val sensible = file.items.mapNotNull { it.toEntry(now) }.filter { it.isNoShortLink() || it.linksAreLinks() }
        val keep = retention()
        val plan = sensible.joined().plannedFor(items.all(), keep.cutoff(now))
        // Checking a link is the slow part, so it is only done for what is new.
        val added = plan.added.map { it.workedOut() }
        val contents =
            Contents(
                file.folders.mapNotNull { it.toPath() },
                file.tags.toNames(),
                added + plan.known.map { it.entry },
            )
        val about =
            ImportSummary(
                exported = file.exported?.toInstantOrNull(),
                total = file.items.size,
                added = added.size,
                completed = plan.completed,
                expired = plan.expired,
                keptDays = keep.days,
                unreadable = file.items.size - sensible.size,
            )
        return FileReading.Ready(about) { add(contents) }
    }

    private fun Entry.isNoShortLink() = item.kind != ItemKind.SHORT_LINK.name

    /** Anything else a phone may open, such as `intent:`, has no business in a short link. */
    private suspend fun Entry.linksAreLinks() =
        listOfNotNull(item.content, item.longUrl).all { link ->
            val reading = readCode(link, format = null)
            (reading.payload as? Payload.Link)?.url == link && reading.inspection?.url != null
        }

    /** Type, cleaned link and verdict, the way the app fills them in when it saves such an item. */
    private suspend fun Entry.workedOut(): Entry {
        if (isWorkedOut) return this
        val format = BarcodeFormat.entries.firstOrNull { it.name == item.format }
        val reading = readCode(item.longUrl ?: item.content, format)
        return copy(
            item =
                item.copy(
                    contentType = reading.payload.type.name,
                    cleanedUrl = reading.inspection?.cleanedUrl.takeIf { item.kind == ItemKind.SCAN.name },
                    verdict = reading.inspection?.verdict?.name,
                ),
            isWorkedOut = true,
        )
    }

    private suspend fun add(contents: Contents): Imported? =
        withContext(dispatcher) {
            val cutoff = retention().cutoff(clock.instant())
            db.stored {
                val names = names()
                contents.folders.forEach { names.folder(it) }
                contents.tags.forEach { names.tag(it) }
                val plan = contents.entries.plannedFor(items.all(), cutoff)
                plan.added.forEach { entry ->
                    val item = entry.workedOut().item.copy(folderId = names.folder(entry.folder))
                    val id = items.insert(item)
                    entry.tags.forEach { items.link(id, names.tag(it)) }
                }
                plan.known.forEach { (here, entry, newTags) ->
                    val after = here.item.completedWith(entry.item.copy(folderId = names.folder(entry.folder)))
                    if (after != here.item) items.update(after)
                    newTags.forEach { items.link(here.item.id, names.tag(it)) }
                }
                Imported(plan.added.size + plan.completed)
            }
        }

    private suspend fun names() =
        Names(
            db.folders().all().associateTo(mutableMapOf()) { (it.parentId to nameKey(it.name)) to it.id },
            db.tags().all().associateTo(mutableMapOf()) { nameKey(it.name) to it.id },
        )

    /** The folders and tags of this phone by name; what isn't there yet is made. */
    private inner class Names(
        private val folders: MutableMap<Pair<Long?, String>, Long>,
        private val tags: MutableMap<String, Long>,
    ) {
        /** Null when the item is in none. */
        suspend fun folder(path: List<String>?): Long? =
            path?.fold(null as Long?) { parent, name ->
                folders.getOrPut(parent to nameKey(name)) {
                    db.folders().insert(FolderEntity(name = name, parentId = parent, createdAt = clock.millis()))
                }
            }

        suspend fun tag(name: String): Long = tags.getOrPut(nameKey(name)) { db.tags().insert(TagEntity(name = name)) }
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
