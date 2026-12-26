package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/**
 * TinyURL's old address for use without an account (M5a plan, F6). TinyURL calls it deprecated but names no end date.
 * It answers with the short link as plain text, and documents no way to choose the ending, so none is sent.
 */
internal object TinyUrlApi : ServiceApi {
    override fun request(
        link: String,
        ending: String?,
    ): Request =
        Request
            .Builder()
            .url(ADDRESS.newBuilder().addQueryParameter("url", link).build())
            .build()

    override fun read(
        status: Int,
        body: String,
    ): ShortenOutcome? =
        when (status) {
            Status.OK -> ShortenOutcome.Made(body)
            // Its text is a web page, not a reason.
            in REFUSALS -> ShortenOutcome.LinkRefused(null)
            else -> null
        }

    private val ADDRESS = "https://tinyurl.com/api-create.php".toHttpUrl()
    private val REFUSALS = setOf(Status.BAD_REQUEST, Status.UNPROCESSABLE)
}
