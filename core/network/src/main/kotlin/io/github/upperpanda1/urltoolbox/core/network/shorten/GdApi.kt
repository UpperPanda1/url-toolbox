package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.network.jsonObject
import io.github.upperpanda1.urltoolbox.core.network.text
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.Request

/**
 * is.gd and v.gd, "two separate URL shorteners" with one interface (M5a plan, F3). The status of a JSON error isn't
 * documented, so only the body counts.
 */
internal class GdApi(
    private val host: String,
) : ServiceApi {
    override fun request(
        link: String,
        ending: String?,
    ): Request {
        val form =
            FormBody
                .Builder()
                .add("format", "json")
                .add("url", link)
                .apply { ending?.let { add("shorturl", it) } }
                .build()
        val url =
            HttpUrl
                .Builder()
                .scheme("https")
                .host(host)
                .addPathSegment("create.php")
                .build()
        return Request
            .Builder()
            .url(url)
            .post(form)
            .build()
    }

    override fun read(
        status: Int,
        body: String,
    ): ShortenOutcome? {
        val answer = jsonObject(body) ?: return null
        val made = answer["shorturl"].text()
        return when {
            made != null -> ShortenOutcome.Made(made)
            else ->
                when (answer["errorcode"].text()) {
                    "1" -> ShortenOutcome.LinkRefused(answer["errormessage"].text())
                    "2" -> ShortenOutcome.EndingUnavailable
                    "3" -> ShortenOutcome.Busy(null)
                    "4" -> ShortenOutcome.ServiceDown
                    else -> null
                }
        }
    }
}
