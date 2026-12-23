package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import java.time.Clock

/**
 * A short link a service just made.
 *
 * @property ending the ending the person asked for, or null when the service chose it.
 * @property verdict what the offline check said about [longUrl].
 */
data class NewShortLink(
    val service: ShortenerId,
    val shortUrl: String,
    val longUrl: String,
    val ending: String?,
    val verdict: Verdict?,
)

/** The short links the person made. They are library items like any other (data-model.md §2). */
interface ShortLinkRepository {
    suspend fun save(link: NewShortLink): SavedItem

    /** The link [service] made for [longUrl] before, with an ending it chose itself. */
    suspend fun find(
        service: ShortenerId,
        longUrl: String,
    ): SavedItem?
}

class RoomShortLinkRepository(
    private val items: LibraryItemDao,
    private val clock: Clock,
) : ShortLinkRepository {
    override suspend fun save(link: NewShortLink): SavedItem {
        val now = clock.millis()
        return items
            .recordShortLink(
                LibraryItemEntity(
                    kind = ItemKind.SHORT_LINK.name,
                    content = link.shortUrl,
                    contentType = ContentType.URL.name,
                    // The search index covers this column and not `longUrl`.
                    finalUrl = link.longUrl,
                    verdict = link.verdict?.name,
                    source = ItemSource.SHORTENER.name,
                    createdAt = now,
                    updatedAt = now,
                    provider = link.service.name,
                    longUrl = link.longUrl,
                    alias = link.ending,
                ),
            ).toSavedItem()
    }

    override suspend fun find(
        service: ShortenerId,
        longUrl: String,
    ): SavedItem? = items.findShortLink(service.name, longUrl)?.toSavedItem()
}
