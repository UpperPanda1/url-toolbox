package io.github.upperpanda1.urltoolbox.core.url.trace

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

    data object Loop : TraceStop
}

data class TraceResult(
    val hops: List<Hop>,
    val stop: TraceStop,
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
