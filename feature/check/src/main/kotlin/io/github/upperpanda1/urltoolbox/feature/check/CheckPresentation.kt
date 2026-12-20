package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.RemovedParam
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import java.net.URI

/** How the screen offers to open the link (ui-build-plan.md §4.5). */
enum class OpenAction {
    /** A filled Open button: the verdict is okay or better. */
    Open,

    /** An outlined Open anyway button: the verdict is caution or danger. */
    OpenAnyway,

    /** No open at all: not a web link (SE-1). */
    None,
}

/** A link that isn't a website, such as `mailto:` or `javascript:`. */
data class NonWeb(
    val scheme: String,
    val dangerous: Boolean,
)

/**
 * One reason with the link it was found on: its copy names that link's host and domain, which for a
 * hop of a trace is not the link the person pasted.
 *
 * @property host the host of the link the finding came from; null for what only the tracer saw.
 */
data class Reason(
    val finding: Finding,
    val host: String?,
    val registrableDomain: String?,
)

/**
 * What one checked link shows (ui-build-plan.md §4.3–4.5).
 *
 * @property cardUrl the link as found, shown on the card.
 * @property goesTo the link it really leads to, when it was unwrapped or traced to a page.
 * @property actionLink what Open, Copy and Share use: the cleaned destination when traced, else the
 *   cleaned link; for a non-web link, the link as written (copied as text only).
 * @property traceHost the host a trace would contact first, or null when the link can't be traced.
 */
data class CheckView(
    val verdict: Verdict,
    val cardUrl: String,
    val cardDomain: String?,
    val goesTo: String?,
    val goesToDomain: String?,
    val actionLink: String,
    val open: OpenAction,
    val reasons: List<Reason>,
    val removed: List<RemovedParam>,
    val unwrappedFromHost: String?,
    val traceHost: String?,
    val nonWeb: NonWeb?,
)

fun present(
    inspection: UrlInspection,
    trace: TraceState,
): CheckView {
    val url = requireNotNull(inspection.url) { "present() needs an inspection that found a link" }
    val offlineVerdict = requireNotNull(inspection.verdict)
    val nonWeb = nonWebOf(inspection)
    val assessment = (trace as? TraceState.Done)?.assessment
    val destination = assessment?.destination
    val destinationInspection = assessment?.hopInspections?.lastOrNull()?.takeIf { destination != null }
    val verdict =
        when {
            assessment == null -> offlineVerdict
            // A clean page can lift "it's a short link" but never a warning about the link as found.
            destination != null && offlineVerdict < Verdict.CAUTION -> assessment.verdict
            // Stopped early: a trace can add a warning but never improve the offline answer.
            else -> maxOf(offlineVerdict, assessment.verdict, compareBy { it.ordinal })
        }
    val unwrapped = inspection.unwrappedFrom != null
    return CheckView(
        verdict = verdict,
        cardUrl = url,
        cardDomain = if (unwrapped) null else inspection.registrableDomain,
        goesTo = destination ?: inspection.cleanedUrl.takeIf { unwrapped },
        goesToDomain = destinationInspection?.registrableDomain ?: inspection.registrableDomain.takeIf { unwrapped },
        actionLink = destinationInspection?.cleanedUrl ?: inspection.cleanedUrl ?: url,
        open =
            when {
                nonWeb != null -> OpenAction.None
                verdict <= Verdict.LOOKS_OKAY -> OpenAction.Open
                else -> OpenAction.OpenAnyway
            },
        reasons =
            reasonsOf(inspection, assessment)
                // "This is a short link: trace it" has done its job once the trace reached a page.
                .filterNot { destination != null && it.finding.kind == FindingKind.KNOWN_SHORTENER }
                .sortedByDescending { it.finding.severity },
        removed = inspection.removedParams,
        unwrappedFromHost = inspection.unwrappedFrom?.let(::hostOf),
        traceHost = inspection.cleanedUrl?.let(::hostOf),
        nonWeb = nonWeb,
    )
}

/** Each finding once, with the first link it was seen on: the link as found, then each hop in order. */
private fun reasonsOf(
    inspection: UrlInspection,
    assessment: TraceAssessment?,
): List<Reason> {
    val sources = listOf(inspection) + assessment?.hopInspections.orEmpty()
    val seen =
        sources.flatMap { source ->
            source.findings.map { Reason(it, source.unicodeHost, source.registrableDomain) }
        }
    val tracerOnly =
        assessment?.findings.orEmpty().map { Reason(it, host = null, registrableDomain = null) }
    return (seen + tracerOnly).distinctBy { it.finding }
}

private fun nonWebOf(inspection: UrlInspection): NonWeb? {
    if (inspection.cleanedUrl != null) return null
    val finding = inspection.findings.firstOrNull { it.kind == FindingKind.NON_HTTP_SCHEME } ?: return null
    return NonWeb(scheme = finding.evidence.removeSuffix(":"), dangerous = finding.severity == Severity.DANGER)
}

/** The host of an http(s) link the engine already normalised (ASCII, percent-encoded). */
private fun hostOf(url: String): String? = runCatching { URI(url).host }.getOrNull()
