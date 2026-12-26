package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.network.jsonObject
import io.github.upperpanda1.urltoolbox.core.network.text
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request

/**
 * T.LY, only with a key (M5b plan, F4). Built from its documentation as read on 2026-12-19; since then the site refuses
 * to be read. An ending isn't sent, because its rule isn't known.
 */
internal object TlyApi : ServiceApi {
    override fun request(
        link: String,
        ending: String?,
    ): Request {
        val body =
            buildJsonObject {
                put("long_url", link)
                // Otherwise an account's own domain could be used, and only links on t.ly count as T.LY's.
                put("domain", "https://t.ly/")
            }
        return Request
            .Builder()
            .url("https://api.t.ly/api/v1/link/shorten")
            .header("Accept", "application/json")
            .post(body.asJsonBody())
            .build()
    }

    override fun read(
        status: Int,
        body: String,
    ): ShortenOutcome? {
        val answer = jsonObject(body)
        val made = answer?.get("short_url").text()
        return when {
            // 403 with a web page is the wall that t.ly's site has, and says nothing about the key.
            status in KEY_REFUSED || (status == Status.FORBIDDEN && answer != null) -> ShortenOutcome.KeyRefused
            made != null -> ShortenOutcome.Made(made)
            status in REFUSALS -> ShortenOutcome.LinkRefused(answer?.get("message").text())
            else -> null
        }
    }

    private val KEY_REFUSED = setOf(Status.UNAUTHORIZED, Status.PAYMENT_REQUIRED)
    private val REFUSALS = setOf(Status.BAD_REQUEST, Status.UNPROCESSABLE)
}
