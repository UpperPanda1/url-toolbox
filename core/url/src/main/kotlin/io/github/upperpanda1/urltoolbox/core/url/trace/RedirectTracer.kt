package io.github.upperpanda1.urltoolbox.core.url.trace

import io.github.upperpanda1.urltoolbox.core.url.net.AddressPolicy
import io.github.upperpanda1.urltoolbox.core.url.net.hostIsBlockedLiteral
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Follows a link's redirects one request at a time (url-safety-engine.md §4). Pure logic: the
 * requests go through [fetcher], so the rules are tested without a network. Cancelling the collector
 * stops the trace before the next request.
 */
class RedirectTracer(
    private val fetcher: HopFetcher,
    private val policy: AddressPolicy,
    private val maxHops: Int = DEFAULT_MAX_HOPS,
    private val budget: Duration = DEFAULT_BUDGET,
) {
    /**
     * The trace as events. The whole trace gets one time [budget] (SE-2): running out stops it as
     * timed out, keeping the hops that finished.
     */
    fun trace(start: String): Flow<TraceEvent> =
        flow {
            val hops = mutableListOf<Hop>()
            val end = withTimeoutOrNull(budget) { run(start, hops) } ?: Step.Stop(TraceStop.Failed(FailReason.TIMEOUT))
            emit(TraceEvent.Finished(TraceResult(hops.toList(), end.stop, end.mayHideMore)))
        }

    private suspend fun FlowCollector<TraceEvent>.run(
        start: String,
        hops: MutableList<Hop>,
    ): Step.Stop {
        var current = start.toHttpUrlOrNull() ?: return Step.Stop(TraceStop.NonWebTarget(start))
        val seen = mutableSetOf<String>()
        while (true) {
            val outcome = visit(current, hops, seen)
            if (outcome is Step.Stop) return outcome
            current = (outcome as Step.Next).url
        }
    }

    private sealed interface Step {
        data class Next(
            val url: HttpUrl,
            val leftBy: LeftBy,
        ) : Step

        data class Stop(
            val stop: TraceStop,
            val mayHideMore: Boolean = false,
        ) : Step
    }

    /** One hop: the checks before the request, the request, and what its answer means. */
    private suspend fun FlowCollector<TraceEvent>.visit(
        url: HttpUrl,
        hops: MutableList<Hop>,
        seen: MutableSet<String>,
    ): Step {
        val request =
            url
                .newBuilder()
                .fragment(null)
                .build()
                .toString()
        val stop =
            when {
                !seen.add(request) -> loopAt(request, hops)
                hops.size >= maxHops -> TraceStop.TooManyRedirects
                hostIsBlockedLiteral(url.host, policy) -> TraceStop.PrivateAddress(url.host)
                else -> null
            }
        if (stop != null) {
            if (stop is TraceStop.PrivateAddress) hops += Hop(url.toString(), status = null)
            return Step.Stop(stop)
        }
        emit(TraceEvent.HopStarted(url.toString(), url.host))
        val response = fetcher.fetch(request)
        return answer(url, response, hops)
    }

    /** Back at [request], seen before: a cookie wall when the way round never left the site, else a loop. */
    private fun loopAt(
        request: String,
        hops: List<Hop>,
    ): TraceStop {
        val round = hops.dropWhile { it.url.substringBefore('#') != request }
        return if (round.all { sameSite(it.url, request) }) TraceStop.NeedsCookies else TraceStop.Loop
    }

    private suspend fun FlowCollector<TraceEvent>.answer(
        url: HttpUrl,
        response: HopResponse,
        hops: MutableList<Hop>,
    ): Step {
        val step = interpret(url, response)
        val hop = Hop(url.toString(), (response as? HopResponse.Answer)?.status, (step as? Step.Next)?.leftBy)
        hops += hop
        emit(TraceEvent.HopDone(hop))
        return step
    }

    private fun interpret(
        url: HttpUrl,
        response: HopResponse,
    ): Step =
        when (response) {
            is HopResponse.TlsFailure -> Step.Stop(TraceStop.TlsProblem)
            is HopResponse.Blocked -> Step.Stop(TraceStop.PrivateAddress(url.host))
            is HopResponse.Failed -> Step.Stop(TraceStop.Failed(response.reason))
            is HopResponse.Answer -> interpretAnswer(url, response)
        }

    /** A redirect or a page refresh leads on; anything else ends the trace. */
    private fun interpretAnswer(
        url: HttpUrl,
        answer: HopResponse.Answer,
    ): Step {
        val onward =
            when {
                answer.status in REDIRECTS -> answer.location?.takeIf { it.isNotBlank() }?.let { it to LeftBy.REDIRECT }
                answer.status in SUCCESS ->
                    // A page that reloads itself every few minutes, as news sites do, is where the link goes.
                    pageRefresh(url, answer)
                        ?.takeUnless { it.substringBefore('#') == url.toString().substringBefore('#') }
                        ?.let { it to LeftBy.PAGE_REDIRECT }
                else -> null
            }
        return if (onward ==
            null
        ) {
            Step.Stop(endOf(answer), answer.html?.let(ScriptRedirect::mayHideMore) == true)
        } else {
            follow(url, onward.first, onward.second)
        }
    }

    /** Where a page sends the browser by itself: the `Refresh` header first, then the meta tag. */
    private fun pageRefresh(
        url: HttpUrl,
        answer: HopResponse.Answer,
    ): String? =
        answer.refresh?.let { RefreshParser.parse(it, url.toString()) }
            ?: answer.html?.let { RefreshParser.findMetaRefresh(it, url.toString()) }

    /** Why an answer that leads nowhere ends the trace. */
    private fun endOf(answer: HopResponse.Answer): TraceStop =
        when {
            answer.status in REDIRECTS -> TraceStop.BrokenRedirect
            answer.challenge || answer.status == TOO_MANY_REQUESTS -> TraceStop.StoppedBySite
            answer.status >= CLIENT_ERROR -> TraceStop.ServerAnswered(answer.status)
            answer.html?.let(ScriptRedirect::sendsOn) == true -> TraceStop.ScriptRedirect
            else -> TraceStop.Destination
        }

    /** Resolves [target] against [base], carrying the fragment over (RFC 9110 §10.2.2). */
    private fun follow(
        base: HttpUrl,
        target: String,
        leftBy: LeftBy,
    ): Step {
        val trimmed = target.trim()
        val scheme =
            SCHEME
                .find(trimmed)
                ?.value
                ?.dropLast(1)
                ?.lowercase()
        val resolved = base.resolve(trimmed)
        return when {
            scheme != null && scheme != "http" && scheme != "https" -> Step.Stop(TraceStop.NonWebTarget(trimmed))
            resolved == null -> Step.Stop(TraceStop.BrokenRedirect)
            resolved.fragment == null && base.fragment != null ->
                Step.Next(resolved.newBuilder().fragment(base.fragment).build(), leftBy)
            else -> Step.Next(resolved, leftBy)
        }
    }

    private companion object {
        const val DEFAULT_MAX_HOPS = 10
        val DEFAULT_BUDGET = 20.seconds
        const val TOO_MANY_REQUESTS = 429
        const val CLIENT_ERROR = 400
        val SUCCESS = 200..299
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
        val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
    }
}
