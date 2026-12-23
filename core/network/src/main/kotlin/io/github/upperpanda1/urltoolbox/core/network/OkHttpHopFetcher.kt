package io.github.upperpanda1.urltoolbox.core.network

import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.HopFetcher
import io.github.upperpanda1.urltoolbox.core.url.trace.HopResponse
import io.github.upperpanda1.urltoolbox.core.url.trace.RefreshParser
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Makes one tracer request with OkHttp: HEAD first, and one GET (at most 64 KB of HTML read) when HEAD
 * isn't allowed or the answer is a page that could refresh itself. Cancelling the coroutine cancels the
 * call. Never throws for network problems; they become [HopResponse] values.
 */
class OkHttpHopFetcher(
    private val client: OkHttpClient,
) : HopFetcher {
    override suspend fun fetch(url: String): HopResponse =
        try {
            val (head, isHtml) =
                execute(
                    Request
                        .Builder()
                        .url(url)
                        .head()
                        .build(),
                ) {
                    it.toAnswer(html = null) to
                        it.isHtml()
                }
            if (needsGet(url, head, isHtml)) {
                val page =
                    execute(
                        Request
                            .Builder()
                            .url(url)
                            .get()
                            .header("Range", "bytes=0-${MAX_BODY_BYTES - 1}")
                            .build(),
                    ) {
                        it.toAnswer(html = if (it.isHtml()) it.readHtmlStart() else null)
                    }
                // An empty page has no first 64 KB to give; the HEAD answer stands.
                if (page.status == RANGE_NOT_SATISFIABLE) head else page
            } else {
                head
            }
        } catch (e: IOException) {
            classify(e)
        }

    /** Network problems become answers the tracer can explain; the most specific type wins. */
    private fun classify(e: IOException): HopResponse =
        when (e) {
            is BlockedAddressException -> HopResponse.Blocked
            is SSLException -> HopResponse.TlsFailure
            is UnknownHostException -> HopResponse.Failed(FailReason.NAME_NOT_FOUND)
            is NoRouteToHostException -> HopResponse.Failed(FailReason.OFFLINE)
            is InterruptedIOException -> HopResponse.Failed(FailReason.TIMEOUT)
            else -> HopResponse.Failed(FailReason.OTHER)
        }

    /**
     * HEAD answered with an error (servers often support only GET properly, so a browser may see something
     * else), or a page whose body or Refresh header could send the browser on. "Too many requests" is
     * respected, not asked again.
     */
    private fun needsGet(
        url: String,
        head: HopResponse.Answer,
        isHtml: Boolean,
    ): Boolean =
        (head.status >= CLIENT_ERROR && head.status != TOO_MANY_REQUESTS) ||
            (head.status in SUCCESS && isHtml && !head.leadsOn(url))

    /** Whether the Refresh header names a link; without one it only reloads the page. */
    private fun HopResponse.Answer.leadsOn(url: String): Boolean =
        refresh?.let { RefreshParser.parse(it, url) } != null

    private fun Response.toAnswer(html: String?): HopResponse.Answer =
        HopResponse.Answer(
            status = code,
            location = header("Location"),
            refresh = header("Refresh"),
            html = html,
            challenge = header("cf-mitigated").equals("challenge", ignoreCase = true),
        )

    private fun Response.isHtml(): Boolean = header("Content-Type")?.contains("text/html", ignoreCase = true) == true

    private fun Response.readHtmlStart(): String {
        val source = body.source()
        source.request(MAX_BODY_BYTES)
        return source.buffer.readUtf8(minOf(source.buffer.size, MAX_BODY_BYTES))
    }

    private suspend fun <T> execute(
        request: Request,
        read: (Response) -> T,
    ): T =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        continuation.resumeWith(Result.failure(e))
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        val result = runCatching { response.use(read) }
                        continuation.resumeWith(result)
                    }
                },
            )
        }

    private companion object {
        const val MAX_BODY_BYTES = 65_536L
        const val CLIENT_ERROR = 400
        const val RANGE_NOT_SATISFIABLE = 416
        const val TOO_MANY_REQUESTS = 429
        val SUCCESS = 200..299
    }
}
