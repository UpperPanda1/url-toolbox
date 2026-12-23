package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** `POST /api/v1/shorten`, without an account (M5a plan, F1). */
internal object SpooMeApi : ServiceApi {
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
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
    }

    override fun read(
        status: Int,
        body: String,
    ): ShortenOutcome? {
        val answer = jsonObject(body) ?: return null
        val made = answer["short_url"].text()
        return when {
            made != null -> ShortenOutcome.Made(made)
            status == CONFLICT -> ShortenOutcome.EndingUnavailable
            status !in REFUSALS -> null
            else -> refusal(answer)
        }
    }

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

    private const val ALIAS = "alias"
    private const val CONFLICT = 409
    private val REFUSALS = setOf(400, 403, 422)
}
