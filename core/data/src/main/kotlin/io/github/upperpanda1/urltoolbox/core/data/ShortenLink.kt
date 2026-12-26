package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.LinkShortener
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * What to shorten, exactly as the service shall get it.
 *
 * @property withKey the screen said that the person's key is used, so it is, or nothing is sent.
 */
data class ShortenRequest(
    val service: ShortenerId,
    val link: String,
    val ending: String?,
    val verdict: Verdict?,
    val withKey: Boolean = false,
)

sealed interface ShortenResult {
    /**
     * @property saved the library item, or null when the phone couldn't store it.
     * @property before the link had been made earlier, so nothing was sent.
     * @property withKey it was made with the person's key, so it is in their account.
     */
    data class Made(
        val link: NewShortLink,
        val saved: SavedItem?,
        val before: Boolean,
        val withKey: Boolean = false,
    ) : ShortenResult

    /** The key can't be read any more. Nothing was sent: without it, the service would make another kind of link. */
    data object KeyUnreadable : ShortenResult

    data class Failed(
        val outcome: ShortenOutcome,
    ) : ShortenResult
}

/**
 * Makes a short link and keeps it. A link that this service shortened before is given back without asking again, as
 * is.gd requests, unless an ending is wanted.
 *
 * @param readKey opens the person's key for a service; asked only for a request that is to carry one.
 */
class ShortenLink(
    private val shortener: LinkShortener,
    private val links: ShortLinkRepository,
    private val readKey: suspend (KeyOwner) -> StoredKey,
) {
    suspend operator fun invoke(request: ShortenRequest): ShortenResult = madeBefore(request) ?: ask(request)

    private suspend fun ask(request: ShortenRequest): ShortenResult {
        val key = if (request.withKey) keyFor(request.service) else null
        if (request.withKey && key == null) return ShortenResult.KeyUnreadable
        return when (val outcome = shortener.shorten(request.service, request.link, request.ending, key)) {
            is ShortenOutcome.Made -> {
                val link =
                    NewShortLink(request.service, outcome.shortUrl, request.link, request.ending, request.verdict)
                // The link exists from here on, so it is kept even when the reader has just left.
                val saved = withContext(NonCancellable) { save(link) }
                ShortenResult.Made(link, saved, before = false, request.withKey)
            }
            else -> ShortenResult.Failed(outcome)
        }
    }

    /** Also the Save button, when it didn't work the first time. Null when the phone can't store it. */
    suspend fun save(link: NewShortLink): SavedItem? = orNull { links.save(link) }

    private suspend fun keyFor(service: ShortenerId): ApiKey? =
        service.keyOwner?.let { (readKey(it) as? StoredKey.Readable)?.key }

    /**
     * With a key for a service that also works without, the earlier link may be from before the key: with a countdown
     * page, or in nobody's account. So it is made anew.
     */
    private suspend fun madeBefore(request: ShortenRequest): ShortenResult.Made? {
        val mayBeAnotherKind = request.withKey && !request.service.needsKey
        val asksAnew = request.ending != null || mayBeAnotherKind
        val item = if (asksAnew) null else orNull { links.find(request.service, request.link) }
        return item?.let {
            val link = NewShortLink(request.service, it.content, request.link, ending = null, it.verdict)
            ShortenResult.Made(link, it, before = true)
        }
    }

    private suspend fun orNull(block: suspend () -> SavedItem?): SavedItem? =
        try {
            block()
        } catch (_: SQLException) {
            null
        }
}
