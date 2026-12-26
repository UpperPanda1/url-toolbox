package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.network.jsonObject
import io.github.upperpanda1.urltoolbox.core.network.text
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request

/** TinyURL's own interface, for people with a key: no countdown page, and an ending of one's own (M5b plan, F3). */
internal object TinyUrlAccountApi : ServiceApi {
    override fun request(
        link: String,
        ending: String?,
    ): Request {
        val body =
            buildJsonObject {
                put("url", link)
                ending?.let { put("alias", it) }
            }
        return Request
            .Builder()
            .url("https://api.tinyurl.com/create")
            .header("Accept", "application/json")
            .post(body.asJsonBody())
            .build()
    }

    override fun read(
        status: Int,
        body: String,
    ): ShortenOutcome? {
        val answer = jsonObject(body)
        val made = (answer?.get("data") as? JsonObject)?.get("tiny_url").text()
        return when {
            refusesKey(status, answer) -> ShortenOutcome.KeyRefused
            made != null -> ShortenOutcome.Made(made)
            status == Status.UNPROCESSABLE ->
                refusal(
                    (answer?.get("errors") as? JsonArray)?.map { it.text() }.orEmpty(),
                )
            else -> null
        }
    }

    /** 403 with a web page is a wall in front of the service, and says nothing about the key. */
    private fun refusesKey(
        status: Int,
        answer: JsonObject?,
    ) = status in KEY_REFUSED ||
        (status == Status.FORBIDDEN && answer != null) ||
        answer?.get("code").text() in KEY_REFUSED_CODES

    /** Only sentences say what was wrong; one about the ending calls it the alias. */
    private fun refusal(errors: List<String?>): ShortenOutcome =
        if (errors.any { it?.contains("alias", ignoreCase = true) == true }) {
            ShortenOutcome.EndingUnavailable
        } else {
            ShortenOutcome.LinkRefused(errors.firstOrNull())
        }

    private val KEY_REFUSED = setOf(Status.UNAUTHORIZED, Status.NOT_ALLOWED)

    /** Not authorized, forbidden, permission denied. */
    private val KEY_REFUSED_CODES = setOf("1", "3", "4")
}
