package io.github.upperpanda1.urltoolbox.core.network

import io.github.upperpanda1.urltoolbox.core.url.net.AddressPolicy
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Proxy
import java.net.ProxySelector
import java.util.concurrent.TimeUnit

/**
 * The OkHttp client the tracer uses (url-safety-engine.md §4, 03-requirements.md SE-2 and PR-3): no
 * redirects followed for us, no cookies, no cache, no retries (each request is a visit the sender may
 * see), a generic User-Agent and no Referer.
 */
object TracerHttpClient {
    const val USER_AGENT = "Mozilla/5.0 (Android; URL Toolbox link checker)"

    data class Timeouts(
        val connectMillis: Long = DEFAULT_PART_MILLIS,
        val readMillis: Long = DEFAULT_PART_MILLIS,
        val callMillis: Long = DEFAULT_CALL_MILLIS,
    )

    /**
     * @param proxy null to honour the system proxy (Orbot users); tests pass [Proxy.NO_PROXY].
     * @param systemProxies where the system proxy comes from when [proxy] is null.
     */
    fun create(
        policy: AddressPolicy,
        dns: Dns = Dns.SYSTEM,
        timeouts: Timeouts = Timeouts(),
        proxy: Proxy? = null,
        systemProxies: () -> ProxySelector? = ProxySelector::getDefault,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .dns(GuardedDns(policy, dns))
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .cookieJar(CookieJar.NO_COOKIES)
            .cache(null)
            .connectTimeout(timeouts.connectMillis, TimeUnit.MILLISECONDS)
            .readTimeout(timeouts.readMillis, TimeUnit.MILLISECONDS)
            .callTimeout(timeouts.callMillis, TimeUnit.MILLISECONDS)
            .apply { if (proxy != null) proxy(proxy) else proxySelector(ResolvingProxySelector(systemProxies)) }
            .addNetworkInterceptor { chain ->
                chain.proceed(
                    chain
                        .request()
                        .newBuilder()
                        .removeHeader("Referer")
                        .removeHeader("Cookie")
                        .header("User-Agent", USER_AGENT)
                        .header("Accept-Language", "en")
                        .build(),
                )
            }.build()

    private const val DEFAULT_PART_MILLIS = 5_000L
    private const val DEFAULT_CALL_MILLIS = 10_000L
}
