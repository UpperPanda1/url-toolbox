package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.network.jsonObject
import io.github.upperpanda1.urltoolbox.core.network.text
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request

/**
 * `POST /api/v1/shorten` (M5a plan, F1). With a key the request is the same, and two more answers mean something: 401
 * for a key it doesn't know, 403 for one without the permission `shorten:create` (M5b plan, F1).
 */
internal class SpooMeApi(
    private val withKey: Boolean,
) : ServiceApi {
    override fun request(
        link: String,
        ending: String?,
    ): Request {
        val body =
            buildJsonObject {
                put("long_url", link)
                ending?.let { put(ALIAS, it) }
            }
        return Request
            .Builder()
            .url("https://spoo.me/api/v1/shorten")
            .header("Accept", "application/json")
            .post(body.asJsonBody())
            .build()
    }

    override fun read(
        status: Int,
        body: String,
    ): ShortenOutcome? {
        if (withKey && status == Status.UNAUTHORIZED) return ShortenOutcome.KeyRefused
        val answer = jsonObject(body) ?: return null
        val made = answer["short_url"].text()
        return when {
            made != null -> ShortenOutcome.Made(made)
            status == Status.CONFLICT -> ShortenOutcome.EndingUnavailable
            withKey && lacksPermission(status, answer) -> ShortenOutcome.KeyRefused
            status !in REFUSALS -> null
            else -> refusal(answer)
        }
    }

    /** A 403 about the link or its ending names the `field` it is about. */
    private fun lacksPermission(
        status: Int,
        answer: JsonObject,
    ) = status == Status.FORBIDDEN && answer["field"].text() == null

    /** 400 and 403 name one `field`; 422 has a list of details, each with the place it is about. */
    private fun refusal(answer: JsonObject): ShortenOutcome {
        val detail = (answer["detail"] as? JsonArray)?.firstOrNull() as? JsonObject
        val field = answer["field"].text() ?: (detail?.get("loc") as? JsonArray)?.lastOrNull().text()
        return if (field == ALIAS) {
            ShortenOutcome.EndingUnavailable
        } else {
            ShortenOutcome.LinkRefused(answer["error"].text() ?: detail?.get("msg").text())
        }
    }

    private companion object {
        const val ALIAS = "alias"
        val REFUSALS = setOf(Status.BAD_REQUEST, Status.FORBIDDEN, Status.UNPROCESSABLE)
    }
}
