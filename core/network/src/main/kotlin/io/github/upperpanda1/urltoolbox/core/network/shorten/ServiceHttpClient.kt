package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.network.ResolvingProxySelector
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import java.net.ProxySelector
import java.util.concurrent.TimeUnit

/**
 * The OkHttp client for services the person chose by name. Https only; no cookies and no cache; no redirect
 * followed, so nobody but the named server gets the link; and nothing sent twice, since a second request could
 * make a second short link. No connection is kept either: one that the server closed meanwhile would fail the
 * next request, which isn't retried.
 */
object ServiceHttpClient {
    /** Says who is asking, as services expect of an app (ADR-0006: never pose as another program). */
    const val USER_AGENT = "URL Toolbox (Android)"

    fun create(
        partMillis: Long = DEFAULT_PART_MILLIS,
        callMillis: Long = DEFAULT_CALL_MILLIS,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
            .cookieJar(CookieJar.NO_COOKIES)
            .cache(null)
            .proxySelector(ResolvingProxySelector(ProxySelector::getDefault))
            .connectTimeout(partMillis, TimeUnit.MILLISECONDS)
            .readTimeout(partMillis, TimeUnit.MILLISECONDS)
            .callTimeout(callMillis, TimeUnit.MILLISECONDS)
            .build()

    private const val DEFAULT_PART_MILLIS = 10_000L
    private const val DEFAULT_CALL_MILLIS = 20_000L
}
