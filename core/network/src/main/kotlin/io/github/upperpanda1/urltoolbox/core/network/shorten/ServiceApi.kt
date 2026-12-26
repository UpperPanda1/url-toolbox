package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/** How to ask one service, and how to read what it says. */
internal interface ServiceApi {
    fun request(
        link: String,
        ending: String?,
    ): Request

    /**
     * What the service said, or null when [body] isn't an answer of this service. A [ShortenOutcome.Made] is only a
     * claim: [OkHttpLinkShortener] checks that the link is the service's own.
     */
    fun read(
        status: Int,
        body: String,
    ): ShortenOutcome?
}

/** How to ask this service with or without a key; null when it can't be asked, or not without one. */
internal fun ShortenerId.api(withKey: Boolean): ServiceApi? =
    when (this) {
        ShortenerId.SPOO_ME -> SpooMeApi(withKey)
        ShortenerId.IS_GD, ShortenerId.V_GD -> GdApi(host)
        ShortenerId.TINYURL -> if (withKey) TinyUrlAccountApi else TinyUrlApi
        ShortenerId.T_LY -> TlyApi.takeIf { withKey }
        ShortenerId.SMARTLNKS -> null
    }

/**
 * The object in [body], or null for anything else: a login page, half an answer, nothing. The parser calls itself for
 * every level, so an answer nested thousands deep could use up the stack and stop the app; it isn't parsed at all.
 */
internal fun jsonObject(body: String): JsonObject? {
    if (body.count { it == '{' || it == '[' } > MAX_BRACKETS) return null
    return try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
}

/** The services' answers have a handful. */
private const val MAX_BRACKETS = 100

/** The statuses of the services whose answers are read by status as well (their documentation, M5b plan). */
internal object Status {
    const val OK = 200
    const val BAD_REQUEST = 400
    const val UNAUTHORIZED = 401
    const val PAYMENT_REQUIRED = 402
    const val FORBIDDEN = 403
    const val NOT_ALLOWED = 405
    const val CONFLICT = 409
    const val UNPROCESSABLE = 422
}

internal fun JsonObject.asJsonBody(): RequestBody = toString().toRequestBody("application/json".toMediaType())

internal fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull
