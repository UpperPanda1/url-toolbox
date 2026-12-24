package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.UndoDelete
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

fun item(
    content: String,
    type: ContentType = ContentType.TEXT,
    at: Instant = Instant.EPOCH,
    cleanedUrl: String? = null,
) = SavedItem(
    id = content.hashCode().toLong(),
    kind = ItemKind.SCAN,
    content = content,
    contentType = type,
    format = BarcodeFormat.QR_CODE,
    verdict = null,
    cleanedUrl = cleanedUrl,
    source = ItemSource.CAMERA,
    scanCount = 1,
    createdAt = at.toEpochMilli(),
    updatedAt = at.toEpochMilli(),
)

fun shortLink(
    shortUrl: String = "https://spoo.me/x7Kq2a",
    longUrl: String? = "https://www.example.org/lemon",
    at: Instant = Instant.EPOCH,
    verdict: Verdict = Verdict.LOOKS_OKAY,
) = item(shortUrl, ContentType.URL, at).copy(
    kind = ItemKind.SHORT_LINK,
    format = null,
    source = ItemSource.SHORTENER,
    verdict = verdict,
    service = ShortenerId.SPOO_ME,
    longUrl = longUrl,
)

fun madeCode(
    content: String,
    type: ContentType,
    at: Instant = Instant.EPOCH,
    look: QrLook = QrLook.CANDY,
) = item(content, type, at).copy(
    // The same text can be in the Library twice, scanned and made.
    id = content.hashCode() + 1L,
    kind = ItemKind.GENERATED,
    source = ItemSource.GENERATOR,
    look = look,
)

/** A library in memory; deleting and undoing work as in the real one. */
class FakeLibrary(
    items: List<SavedItem>,
) : LibraryRepository {
    val stored = MutableStateFlow(items)
    val limits = mutableListOf<Int>()

    override fun recent(limit: Int): Flow<List<SavedItem>> {
        limits += limit
        return stored.map { all -> all.sortedByDescending { it.updatedAt }.take(limit) }
    }

    override suspend fun delete(id: Long): UndoDelete? {
        val item = stored.value.firstOrNull { it.id == id } ?: return null
        stored.update { it - item }
        return UndoDelete { stored.update { it + item } }
    }

    override suspend fun save(scan: NewScan): SavedItem = error("the Library never saves")

    override suspend fun find(content: String): SavedItem? = null

    override fun historySize(): Flow<Int> = stored.map { it.size }

    override suspend fun clearHistory() = 0

    override suspend fun applyRetention(retention: HistoryRetention) = 0
}
