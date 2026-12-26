package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.LinkShortener
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.network.answerTo
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.time.Clock
import javax.net.ssl.SSLException

/**
 * Asks a service for a short link with one request (M5a plan). Whatever answers, only a link on that service's own
 * host counts as a short link: a hotel's login page also answers "200 OK".
 *
 * @param client from [ServiceHttpClient].
 */
class OkHttpLinkShortener(
    private val client: OkHttpClient,
    private val clock: Clock,
) : LinkShortener {
    override suspend fun shorten(
        service: ShortenerId,
        link: String,
        ending: String?,
        key: ApiKey?,
    ): ShortenOutcome {
        // A key only ever goes to the service it belongs to.
        val own = key.takeIf { service.keyOwner != null }
        val api = service.api(withKey = own != null) ?: return ShortenOutcome.KeyRefused
        val request =
            api
                .request(link, ending)
                .newBuilder()
                .header("User-Agent", ServiceHttpClient.USER_AGENT)
                .apply { own?.let { header("Authorization", "Bearer ${it.secret}") } }
                .build()
        return try {
            client.answerTo(request) { read(service, api, it) }
        } catch (_: SSLException) {
            // Whoever answered can't prove to be the service; the link wasn't sent.
            ShortenOutcome.ServiceDown
        } catch (_: InterruptedIOException) {
            ShortenOutcome.Unreachable(timedOut = true)
        } catch (_: IOException) {
            ShortenOutcome.Unreachable(timedOut = false)
        }
    }

    private fun read(
        service: ShortenerId,
        api: ServiceApi,
        response: Response,
    ): ShortenOutcome {
        val said = api.read(response.code, response.start())
        return when {
            said is ShortenOutcome.Made -> ownLink(said.shortUrl, service.host) ?: ShortenOutcome.ServiceDown
            said is ShortenOutcome.LinkRefused ->
                ShortenOutcome.LinkRefused(shortened(said.message))
            said is ShortenOutcome.Busy || (said == null && response.code == TOO_MANY_REQUESTS) ->
                ShortenOutcome.Busy(retryAfterSeconds(response.header("Retry-After"), clock.instant()))
            else -> said ?: ShortenOutcome.ServiceDown
        }
    }

    /** The service's reason, cut to a length a screen can show; null when there is none. */
    private fun shortened(message: String?): String? = message?.trim()?.take(MAX_MESSAGE)?.ifEmpty { null }

    private fun Response.start(): String {
        val source = body.source()
        source.request(MAX_BODY_BYTES)
        return source.buffer.readUtf8(minOf(source.buffer.size, MAX_BODY_BYTES))
    }

    /** [text] as an https link when it is one on [host] and names a page there; null for anything else. */
    private fun ownLink(
        text: String,
        host: String,
    ): ShortenOutcome.Made? {
        val url = text.trim().takeIf { it.length <= MAX_SHORT_LINK }?.toHttpUrlOrNull() ?: return null
        val usualPort = if (url.isHttps) HTTPS_PORT else HTTP_PORT
        val own = url.host == host && url.port == usualPort && url.username.isEmpty() && url.password.isEmpty()
        val oneEnding = url.pathSize == 1 && url.pathSegments[0].isNotEmpty() && WHITESPACE !in url.pathSegments[0]
        if (!own || !oneEnding) return null
        return ShortenOutcome.Made(
            url
                .newBuilder()
                .scheme("https")
                .port(HTTPS_PORT)
                .build()
                .toString(),
        )
    }

    private companion object {
        const val MAX_BODY_BYTES = 65_536L
        const val MAX_MESSAGE = 200

        /** Far more than any service makes; a page of text is not a link. */
        const val MAX_SHORT_LINK = 200
        const val HTTPS_PORT = 443
        const val HTTP_PORT = 80
        const val TOO_MANY_REQUESTS = 429
        const val WHITESPACE = ' '
    }
}
