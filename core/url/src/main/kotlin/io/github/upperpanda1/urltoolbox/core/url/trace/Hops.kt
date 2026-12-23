package io.github.upperpanda1.urltoolbox.core.url.trace

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Fetches one hop. The OkHttp version lives in `:core:network`; tests use a fake. */
fun interface HopFetcher {
    /** Requests [url] (http or https, no fragment) once, without following redirects. */
    suspend fun fetch(url: String): HopResponse
}

/** What one request came back with. */
sealed interface HopResponse {
    /**
     * The server answered.
     *
     * @property location the `Location` header, as sent.
     * @property refresh the `Refresh` header, as sent.
     * @property html the start of an HTML body (at most 64 KB), when one was read.
     * @property challenge true when the answer is a bot check rather than the page (for example a
     *   `cf-mitigated: challenge` header).
     */
    data class Answer(
        val status: Int,
        val location: String?,
        val refresh: String?,
        val html: String?,
        val challenge: Boolean = false,
    ) : HopResponse

    /** The TLS certificate couldn't be verified. */
    data object TlsFailure : HopResponse

    /** The name resolved to an address the policy refuses, so nothing was sent. */
    data object Blocked : HopResponse

    /** The request failed before an answer. */
    data class Failed(
        val reason: FailReason,
    ) : HopResponse
}

enum class FailReason { NAME_NOT_FOUND, TIMEOUT, OFFLINE, OTHER }

/** How the browser was sent on from a hop. */
enum class LeftBy { REDIRECT, PAGE_REDIRECT }

/**
 * One link in the chain.
 *
 * @property status the HTTP status, or null when no answer came (refused, failed, never contacted).
 * @property leftBy how this hop sent the browser on, or null for the last one.
 */
data class Hop(
    val url: String,
    val status: Int?,
    val leftBy: LeftBy? = null,
)

/** Why tracing ended (url-safety-engine.md §4, hop outcomes). */
sealed interface TraceStop {
    /** The last hop answered with a page: that's where the link goes. */
    data object Destination : TraceStop

    /** The last hop answered with a client or server error code. */
    data class ServerAnswered(
        val status: Int,
    ) : TraceStop

    /** Rate-limited or a bot check: it may redirect further. */
    data object StoppedBySite : TraceStop

    data object BrokenRedirect : TraceStop

    /** A redirect to a link that isn't a website (`intent:`, `javascript:`); not followed. */
    data class NonWebTarget(
        val target: String,
    ) : TraceStop

    data object TlsProblem : TraceStop

    /** The next hop is a private or local address; not contacted. */
    data class PrivateAddress(
        val host: String,
    ) : TraceStop

    data class Failed(
        val reason: FailReason,
    ) : TraceStop

    data object TooManyRedirects : TraceStop

    /** Redirects in a loop through more than one site. */
    data object Loop : TraceStop

    /**
     * A site keeps redirecting to itself. Sites that insist on a cookie do that to visitors without one, and
     * the tracer never sends any, so this is as far as it can see; the link does lead to this site.
     */
    data object NeedsCookies : TraceStop

    /** The last page shows nothing and sends the browser on with a script, which is never run. */
    data object ScriptRedirect : TraceStop
}

/**
 * A finished trace.
 *
 * @property mayHideMore the last page was too long to read whole and may still send the browser on.
 */
data class TraceResult(
    val hops: List<Hop>,
    val stop: TraceStop,
    val mayHideMore: Boolean = false,
)

/** Progress of a trace, so the screen can name the host being contacted (PR-2). */
sealed interface TraceEvent {
    data class HopStarted(
        val url: String,
        val host: String,
    ) : TraceEvent

    data class HopDone(
        val hop: Hop,
    ) : TraceEvent

    data class Finished(
        val result: TraceResult,
    ) : TraceEvent
}

/** Whether two web links belong to the same registrable domain (or the same host, when there is none). */
internal fun sameSite(
    a: String,
    b: String,
): Boolean {
    val first = a.toHttpUrlOrNull() ?: return false
    val second = b.toHttpUrlOrNull() ?: return false
    return (first.topPrivateDomain() ?: first.host) == (second.topPrivateDomain() ?: second.host)
}
