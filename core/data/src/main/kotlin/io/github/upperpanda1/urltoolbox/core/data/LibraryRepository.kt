package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** A scan to save: the code's text and what the engine found, if it was a link. */
data class NewScan(
    val content: String,
    val contentType: ContentType,
    val format: BarcodeFormat?,
    val source: ItemSource,
    val verdict: Verdict?,
    val cleanedUrl: String?,
)

/** Saves scans and clears old ones (data-model.md §4, §5). [LibraryBrowser] looks through what is saved. */
interface LibraryRepository {
    /** Saves [scan], or counts it again when the same text was scanned before. */
    suspend fun save(scan: NewScan): SavedItem

    /** The scan of exactly this text, if it was saved. */
    suspend fun find(content: String): SavedItem?

    /** How many scans [clearHistory] would delete. */
    fun historySize(): Flow<Int>

    /**
     * Deletes every scan that the person hasn't kept (data-model.md §5); returns how many went, or null when the
     * phone couldn't.
     */
    suspend fun clearHistory(): Int?

    /** Deletes scans older than [retention] that the person hasn't kept; returns how many went. */
    suspend fun applyRetention(retention: HistoryRetention): Int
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

    override suspend fun find(content: String): SavedItem? = items.find(ItemKind.SCAN.name, content)?.toSavedItem()

    override fun historySize(): Flow<Int> = items.countUnkept(ItemKind.SCAN.name)

    override suspend fun clearHistory(): Int? =
        try {
            items.deleteUnkept(ItemKind.SCAN.name, before = Long.MAX_VALUE)
        } catch (_: SQLException) {
            // Deleting needs room for a moment, too, and a full phone has none.
            null
        }

    override suspend fun applyRetention(retention: HistoryRetention): Int {
        val cutoff = retention.cutoff(clock.instant()) ?: return 0
        return items.deleteUnkept(ItemKind.SCAN.name, before = cutoff)
    }
}

/** Scans last seen before this are deleted, unless the person kept them. Null when none are. */
internal fun HistoryRetention.cutoff(now: Instant): Long? =
    days?.let { now.minus(Duration.ofDays(it.toLong())).toEpochMilli() }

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
        title = title,
        labelColor = colorLabel?.let { name -> LabelColor.entries.firstOrNull { it.name == name } },
    )

private inline fun <reified E : Enum<E>> enumOr(
    name: String,
    fallback: E,
): E = enumValues<E>().firstOrNull { it.name == name } ?: fallback
