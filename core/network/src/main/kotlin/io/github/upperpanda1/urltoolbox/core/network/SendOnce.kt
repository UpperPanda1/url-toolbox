package io.github.upperpanda1.urltoolbox.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Makes OkHttp send a request exactly once: a second one could make a second short link, or be a second visit that a
 * link's sender sees. Turning retries off isn't enough, because OkHttp still repeats a request that was answered with
 * "503, Retry-After: 0"; without that header it doesn't.
 */
internal fun OkHttpClient.Builder.sendOnce(): OkHttpClient.Builder =
    retryOnConnectionFailure(false).addNetworkInterceptor(NoSecondTry)

private object NoSecondTry : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        return if (response.code == UNAVAILABLE) response.newBuilder().removeHeader("Retry-After").build() else response
    }

    private const val UNAVAILABLE = 503
}
