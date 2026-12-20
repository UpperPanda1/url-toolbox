package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import kotlinx.coroutines.flow.Flow

/** Runs a redirect trace. The app backs it with the OkHttp tracer; tests use a script. */
interface TraceRunner {
    fun trace(url: String): Flow<TraceEvent>

    /** True when a system proxy would carry the requests for [url] (url-safety-engine.md §4). */
    fun usesProxy(url: String): Boolean
}
