package io.github.upperpanda1.urltoolbox.feature.scanner

import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.UndoDelete
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Counts repeated scans as the real one does; what the scanner never calls does nothing. */
class FakeLibrary : LibraryRepository {
    val items = mutableListOf<SavedItem>()

    override suspend fun save(scan: NewScan): SavedItem {
        val earlier = find(scan.content)
        val item =
            SavedItem(
                id = earlier?.id ?: (items.size + 1L),
                kind = ItemKind.SCAN,
                content = scan.content,
                contentType = scan.contentType,
                format = scan.format,
                verdict = scan.verdict,
                cleanedUrl = scan.cleanedUrl,
                source = scan.source,
                scanCount = (earlier?.scanCount ?: 0) + 1,
                createdAt = 0,
                updatedAt = 0,
            )
        items.remove(earlier)
        items += item
        return item
    }

    override suspend fun find(content: String) = items.firstOrNull { it.content == content }

    override fun recent(limit: Int): Flow<List<SavedItem>> = emptyFlow()

    override suspend fun delete(id: Long): UndoDelete? = null

    override fun historySize(): Flow<Int> = emptyFlow()

    override suspend fun clearHistory() = 0

    override suspend fun applyRetention(retention: HistoryRetention) = 0
}
