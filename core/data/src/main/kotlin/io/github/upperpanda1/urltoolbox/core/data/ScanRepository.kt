package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedScan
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

/** Saved scans (data-model.md §4, §5). Folders, tags and search arrive with the library screen (M3). */
interface ScanRepository {
    /** Saves [scan], or counts it again when the same text was scanned before. */
    suspend fun save(scan: NewScan): SavedScan

    /** Most recently scanned first, updated after every save. */
    fun recent(limit: Int = RECENT_LIMIT): Flow<List<SavedScan>>

    /** Deletes scans older than [retention] that the person hasn't kept; returns how many went. */
    suspend fun applyRetention(retention: HistoryRetention): Int

    companion object {
        const val RECENT_LIMIT = 50
    }
}

class RoomScanRepository(
    private val items: LibraryItemDao,
    private val clock: Clock,
) : ScanRepository {
    override suspend fun save(scan: NewScan): SavedScan {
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
            ).toSavedScan()
    }

    override fun recent(limit: Int): Flow<List<SavedScan>> =
        items.newest(ItemKind.SCAN.name, limit).map { rows -> rows.map { it.toSavedScan() } }

    override suspend fun applyRetention(retention: HistoryRetention): Int {
        val days = retention.days ?: return 0
        val cutoff = clock.instant().minus(Duration.ofDays(days.toLong())).toEpochMilli()
        return items.deleteUnkept(ItemKind.SCAN.name, before = cutoff)
    }
}

/** Unknown stored names (from a newer or older version) fall back instead of failing to load. */
internal fun LibraryItemEntity.toSavedScan() =
    SavedScan(
        id = id,
        content = content,
        contentType = enumOr(contentType, ContentType.TEXT),
        format = format?.let { enumOr(it, BarcodeFormat.OTHER) },
        verdict = verdict?.let { name -> Verdict.entries.firstOrNull { it.name == name } },
        cleanedUrl = cleanedUrl,
        source = enumOr(source, ItemSource.MANUAL),
        scanCount = scanCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

private inline fun <reified E : Enum<E>> enumOr(
    name: String,
    fallback: E,
): E = enumValues<E>().firstOrNull { it.name == name } ?: fallback
