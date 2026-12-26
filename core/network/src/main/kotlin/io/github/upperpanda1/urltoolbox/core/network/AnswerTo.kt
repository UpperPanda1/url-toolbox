package io.github.upperpanda1.urltoolbox.core.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import javax.net.ssl.SSLException

/**
 * Makes one request and gives what [read] takes from its answer, on OkHttp's own thread. Cancelling the coroutine
 * cancels the request; a network problem is thrown as the [IOException] it is.
 */
internal suspend fun <T> OkHttpClient.answerTo(
    request: Request,
    read: (Response) -> T,
): T =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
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
                    continuation.resumeWith(runCatching { response.use(read) })
                }
            },
        )
    }

/**
 * [answerTo] for a service that is asked by name, where a network problem is an outcome like any other.
 *
 * @param notTheirs when whoever answered can't prove to be the service; the request wasn't sent then.
 * @param unreachable given whether it took too long.
 */
internal suspend fun <T> OkHttpClient.outcomeOf(
    request: Request,
    notTheirs: T,
    unreachable: (timedOut: Boolean) -> T,
    read: (Response) -> T,
): T =
    try {
        answerTo(request, read)
    } catch (_: SSLException) {
        notTheirs
    } catch (_: InterruptedIOException) {
        unreachable(true)
    } catch (_: IOException) {
        unreachable(false)
    }

/** The first [bytes] of the answer as text. */
internal fun Response.startOf(bytes: Long): String {
    val source = body.source()
    source.request(bytes)
    return source.buffer.readUtf8(minOf(source.buffer.size, bytes))
}
