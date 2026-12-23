package io.github.upperpanda1.urltoolbox.core.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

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
