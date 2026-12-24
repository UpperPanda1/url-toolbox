package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration

/** A scan to save: the code's text and what the engine found, if it was a link. */
data class NewScan(
    val content: String,
    val contentType: ContentType,
    val format: BarcodeFormat?,
    val source: ItemSource,
    val verdict: Verdict?,
    val cleanedUrl: String?,
)

/** Puts a deleted item back. Holds the item, so the database's own types stay in this module. */
fun interface UndoDelete {
    suspend fun undo()
}

/** The saved items (data-model.md §4, §5). Folders, tags and search arrive with the library screen (M3). */
interface LibraryRepository {
    /** Saves [scan], or counts it again when the same text was scanned before. */
    suspend fun save(scan: NewScan): SavedItem

    /** Items of every kind, the most recently scanned first, updated after every change. */
    fun recent(limit: Int = RECENT_LIMIT): Flow<List<SavedItem>>

    /** The scan of exactly this text, if it was saved. */
    suspend fun find(content: String): SavedItem?

    /** Deletes one item; null when it was already gone. */
    suspend fun delete(id: Long): UndoDelete?

    /** How many scans [clearHistory] would delete. */
    fun historySize(): Flow<Int>

    /** Deletes every scan that the person hasn't kept (data-model.md §5); returns how many went. */
    suspend fun clearHistory(): Int

    /** Deletes scans older than [retention] that the person hasn't kept; returns how many went. */
    suspend fun applyRetention(retention: HistoryRetention): Int

    companion object {
        const val RECENT_LIMIT = 50
    }
}

class RoomLibraryRepository(
    private val items: LibraryItemDao,
    private val clock: Clock,
) : LibraryRepository {
    override suspend fun save(scan: NewScan): SavedItem {
        val now = clock.millis()
        return items
            .recordScan(
                LibraryItemEntity(
                    kind = ItemKind.SCAN.name,
                    content = scan.content,
                    contentType = scan.contentType.name,
                    format = scan.format?.name,
                    cleanedUrl = scan.cleanedUrl,
                    verdict = scan.verdict?.name,
                    source = scan.source.name,
                    createdAt = now,
                    updatedAt = now,
                ),
            ).toSavedItem()
    }

    override fun recent(limit: Int): Flow<List<SavedItem>> =
        items.newest(limit).map { rows -> rows.map { it.toSavedItem() } }

    override suspend fun find(content: String): SavedItem? = items.find(ItemKind.SCAN.name, content)?.toSavedItem()

    override suspend fun delete(id: Long): UndoDelete? = items.take(id)?.let { UndoDelete { items.putBack(it) } }

    override fun historySize(): Flow<Int> = items.countUnkept(ItemKind.SCAN.name)

    override suspend fun clearHistory(): Int = items.deleteUnkept(ItemKind.SCAN.name, before = Long.MAX_VALUE)

    override suspend fun applyRetention(retention: HistoryRetention): Int {
        val days = retention.days ?: return 0
        val cutoff = clock.instant().minus(Duration.ofDays(days.toLong())).toEpochMilli()
        return items.deleteUnkept(ItemKind.SCAN.name, before = cutoff)
    }
}

/** Unknown stored names (from a newer or older version) fall back instead of failing to load. */
internal fun LibraryItemEntity.toSavedItem() =
    SavedItem(
        id = id,
        kind = enumOr(kind, ItemKind.SCAN),
        content = content,
        contentType = enumOr(contentType, ContentType.TEXT),
        format = format?.let { enumOr(it, BarcodeFormat.OTHER) },
        verdict = verdict?.let { name -> Verdict.entries.firstOrNull { it.name == name } },
        cleanedUrl = cleanedUrl,
        source = enumOr(source, ItemSource.MANUAL),
        scanCount = scanCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        service = provider?.let { name -> ShortenerId.entries.firstOrNull { it.name == name } },
        longUrl = longUrl,
        look = if (kind == ItemKind.GENERATED.name) lookOf(styleJson) else null,
    )

private inline fun <reified E : Enum<E>> enumOr(
    name: String,
    fallback: E,
): E = enumValues<E>().firstOrNull { it.name == name } ?: fallback
