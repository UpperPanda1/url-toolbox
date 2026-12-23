package io.github.upperpanda1.urltoolbox.core.url.trace

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import io.github.upperpanda1.urltoolbox.core.url.VerdictScorer
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A finished trace, judged as a whole: every hop runs through the offline checks, so a lookalike in
 * the middle of the chain is caught, and the tracer adds what only a trace can see (url-safety-engine.md
 * §4 and §6).
 *
 * @property hopInspections one offline inspection per hop, in order.
 * @property findings every hop's findings plus the tracer's, distinct, most serious first.
 * @property destination where the link goes, when the trace reached a page; null when it stopped early, or on a
 *   page that hides what comes next (a shortener's own page, a script redirect).
 */
data class TraceAssessment(
    val result: TraceResult,
    val hopInspections: List<UrlInspection>,
    val findings: List<Finding>,
    val verdict: Verdict,
    val destination: String?,
)

fun TraceResult.assess(inspector: UrlInspector): TraceAssessment {
    val inspections = hops.map { inspector.inspectUrl(it.url) }
    val findings =
        (inspections.flatMap { it.findings } + downgrades() + stopFindings(inspector, inspections))
            .distinct()
            .sortedByDescending { it.severity }
    val allHttps = hops.isNotEmpty() && hops.all { it.url.startsWith("https://") }
    val reached =
        stop == TraceStop.Destination || stop == TraceStop.NeedsCookies || stop is TraceStop.ServerAnswered
    // A short link that answers with a page of its own (a countdown, an ad, "link not found") didn't lead on.
    val hidden =
        stop == TraceStop.ScriptRedirect ||
            (
                reached &&
                    inspections
                        .lastOrNull()
                        ?.findings
                        .orEmpty()
                        .any { it.kind == FindingKind.KNOWN_SHORTENER }
            )
    return TraceAssessment(
        result = this,
        hopInspections = inspections,
        findings = findings,
        verdict =
            VerdictScorer.score(
                findings,
                // No finished hop says nothing about transport, so it adds no plain-HTTP caution.
                isHttps = hops.lastOrNull()?.url?.startsWith("https://") ?: true,
                // The scorer gives SAFE only when no finding is a caution or worse.
                tracedClean = stop == TraceStop.Destination && allHttps && !mayHideMore,
                destinationHidden = hidden,
            ),
        destination = if (reached && !hidden) hops.lastOrNull()?.url else null,
    )
}

/** An https hop that sent the browser on over plain http. */
private fun TraceResult.downgrades(): List<Finding> =
    hops.zipWithNext().mapNotNull { (from, to) ->
        if (from.url.startsWith("https://") && to.url.startsWith("http://")) {
            Finding(FindingKind.HTTPS_DOWNGRADE, Severity.CAUTION, "${host(from.url)} → ${host(to.url)}")
        } else {
            null
        }
    }

private fun TraceResult.stopFindings(
    inspector: UrlInspector,
    inspections: List<UrlInspection>,
): List<Finding> =
    when (val end = stop) {
        TraceStop.TlsProblem -> listOf(Finding(FindingKind.TLS_PROBLEM, Severity.CAUTION, host(hops.last().url)))
        TraceStop.TooManyRedirects ->
            listOf(
                Finding(FindingKind.TOO_MANY_REDIRECTS, Severity.CAUTION, "${hops.size} steps"),
            )
        TraceStop.ScriptRedirect ->
            listOf(Finding(FindingKind.SCRIPT_REDIRECT, Severity.INFO, host(hops.last().url)))
        TraceStop.Loop -> listOf(Finding(FindingKind.REDIRECT_LOOP, Severity.CAUTION, host(hops.last().url)))
        is TraceStop.NonWebTarget -> inspector.inspectUrl(end.target).findings
        is TraceStop.PrivateAddress -> {
            // A private IP literal is already flagged by the offline check; a name only the DNS revealed is not.
            val flagged = inspections.lastOrNull()?.findings?.any { it.kind == FindingKind.PRIVATE_ADDRESS } == true
            if (flagged) emptyList() else listOf(Finding(FindingKind.PRIVATE_ADDRESS, Severity.CAUTION, end.host))
        }
        else -> emptyList()
    }

private fun host(url: String): String = url.toHttpUrlOrNull()?.host ?: url
