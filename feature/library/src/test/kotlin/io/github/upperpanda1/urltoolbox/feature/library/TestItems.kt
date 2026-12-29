package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.DeleteResult
import io.github.upperpanda1.urltoolbox.core.data.LibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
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

/** Its verdict is what a trace or a scanner said at the time. */
fun keptLink(
    link: String,
    at: Instant = Instant.EPOCH,
    verdict: Verdict = Verdict.LOOKS_OKAY,
) = item(link, ContentType.URL, at).copy(
    id = link.hashCode() + 2L,
    kind = ItemKind.LINK,
    format = null,
    source = ItemSource.MANUAL,
    verdict = verdict,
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
) : LibraryBrowser {
    val stored = MutableStateFlow(items)
    val limits = mutableListOf<Int>()
    val searches = mutableListOf<String>()

    fun change(
        which: (SavedItem) -> Boolean,
        how: (SavedItem) -> SavedItem,
    ) = stored.update { all -> all.map { if (which(it)) how(it) else it } }

    override val kinds: Flow<Set<ItemKind>> = stored.map { all -> all.map { it.kind }.toSet() }

    override fun items(
        place: Place,
        kind: ItemKind?,
        limit: Int,
    ): Flow<List<SavedItem>> {
        limits += limit
        return newest(limit) { item ->
            (kind == null || item.kind == kind) &&
                when (place) {
                    Place.All -> true
                    is Place.InFolder -> item.folder?.id == place.id
                    Place.Unsorted -> item.folder == null
                    is Place.WithTag -> item.tags.any { it.id == place.id }
                }
        }
    }

    /** Finds more roughly than the real one: any part of the text, a label or a name. */
    override fun search(
        typed: String,
        kind: ItemKind?,
        limit: Int,
    ): Flow<List<SavedItem>> {
        searches += typed
        return newest(limit) { item ->
            (kind == null || item.kind == kind) &&
                (listOfNotNull(item.content, item.title, item.longUrl, item.folder?.name) + item.tags.map { it.name })
                    .any { it.contains(typed, ignoreCase = true) }
        }
    }

    private fun newest(
        limit: Int,
        matches: (SavedItem) -> Boolean,
    ) = stored.map { all -> all.filter(matches).sortedByDescending { it.updatedAt }.take(limit) }

    /** Nothing can be deleted or put back, as on a full phone. */
    var full = false

    override suspend fun delete(ids: Set<Long>): DeleteResult {
        if (full) return DeleteResult.Failed
        val taken = stored.value.filter { it.id in ids }.ifEmpty { return DeleteResult.NothingThere }
        stored.update { it - taken.toSet() }
        return DeleteResult.Done(taken.size) {
            if (!full) stored.update { it + taken }
            !full
        }
    }
}
