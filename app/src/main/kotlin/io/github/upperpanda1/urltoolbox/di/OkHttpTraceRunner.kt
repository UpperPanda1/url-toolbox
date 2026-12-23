package io.github.upperpanda1.urltoolbox.di

import io.github.upperpanda1.urltoolbox.core.network.OkHttpHopFetcher
import io.github.upperpanda1.urltoolbox.core.network.TracerHttpClient
import io.github.upperpanda1.urltoolbox.core.url.net.PublicAddressesOnly
import io.github.upperpanda1.urltoolbox.core.url.trace.RedirectTracer
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.feature.check.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.feature.check.TraceRunner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.Proxy
import java.net.ProxySelector
import java.net.URI
import javax.inject.Inject

/**
 * The redirect tracer on OkHttp (url-safety-engine.md §4): no cookies, no cache, no redirects followed
 * by OkHttp itself, and a DNS that refuses private addresses. The client is built on first use, so an
 * app that never traces never creates it. The trace runs on the default dispatcher: each hop is parsed
 * and inspected (pages of up to 64 KB), which must stay off the main thread.
 */
class OkHttpTraceRunner
    @Inject
    constructor(
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) : TraceRunner {
        private val tracer by lazy {
            RedirectTracer(OkHttpHopFetcher(TracerHttpClient.create(PublicAddressesOnly)), PublicAddressesOnly)
        }

        override fun trace(url: String): Flow<TraceEvent> = tracer.trace(url).flowOn(dispatcher)

        override fun usesProxy(url: String): Boolean {
            // Only the scheme and host matter to a proxy, and java.net.URI can't read every link browsers open.
            val link = url.toHttpUrlOrNull() ?: return false
            val site = runCatching { URI(link.scheme, link.host, "/", null) }.getOrNull() ?: return false
            return ProxySelector
                .getDefault()
                ?.select(site)
                .orEmpty()
                .any { it.type() != Proxy.Type.DIRECT }
        }
    }
