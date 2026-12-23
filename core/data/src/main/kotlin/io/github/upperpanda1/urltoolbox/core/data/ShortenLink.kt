package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import io.github.upperpanda1.urltoolbox.core.model.LinkShortener
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** What to shorten, exactly as the service shall get it. */
data class ShortenRequest(
    val service: ShortenerId,
    val link: String,
    val ending: String?,
    val verdict: Verdict?,
)

sealed interface ShortenResult {
    /**
     * @property saved the library item, or null when the phone couldn't store it.
     * @property before the link had been made earlier, so nothing was sent.
     */
    data class Made(
        val link: NewShortLink,
        val saved: SavedItem?,
        val before: Boolean,
    ) : ShortenResult

    data class Failed(
        val outcome: ShortenOutcome,
    ) : ShortenResult
}

/**
 * Makes a short link and keeps it. A link that this service shortened before is given back without asking again, as
 * is.gd requests, unless an ending is wanted.
 */
class ShortenLink(
    private val shortener: LinkShortener,
    private val links: ShortLinkRepository,
) {
    suspend operator fun invoke(request: ShortenRequest): ShortenResult {
        madeBefore(request)?.let { return it }
        return when (val outcome = shortener.shorten(request.service, request.link, request.ending)) {
            is ShortenOutcome.Made -> {
                val link =
                    NewShortLink(request.service, outcome.shortUrl, request.link, request.ending, request.verdict)
                // The link exists from here on, so it is kept even when the reader has just left.
                val saved = withContext(NonCancellable) { save(link) }
                ShortenResult.Made(link, saved, before = false)
            }
            else -> ShortenResult.Failed(outcome)
        }
    }

    /** Also the Save button, when it didn't work the first time. Null when the phone can't store it. */
    suspend fun save(link: NewShortLink): SavedItem? = orNull { links.save(link) }

    private suspend fun madeBefore(request: ShortenRequest): ShortenResult.Made? {
        if (request.ending != null) return null
        val item = orNull { links.find(request.service, request.link) } ?: return null
        val link = NewShortLink(request.service, item.content, request.link, ending = null, item.verdict)
        return ShortenResult.Made(link, item, before = true)
    }

    private suspend fun orNull(block: suspend () -> SavedItem?): SavedItem? =
        try {
            block()
        } catch (_: SQLException) {
            null
        }
}
