package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.RemovedParam
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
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
    val findings: List<Finding>,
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
            destination != null -> assessment.verdict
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
        findings =
            (inspection.findings + assessment?.findings.orEmpty())
                .distinct()
                // "This is a short link: trace it" has done its job once the trace reached a page.
                .filterNot { destination != null && it.kind == FindingKind.KNOWN_SHORTENER }
                .sortedByDescending { it.severity },
        removed = inspection.removedParams,
        unwrappedFromHost = inspection.unwrappedFrom?.let(::hostOf),
        traceHost = inspection.cleanedUrl?.let(::hostOf),
        nonWeb = nonWeb,
    )
}

private fun nonWebOf(inspection: UrlInspection): NonWeb? {
    if (inspection.cleanedUrl != null) return null
    val finding = inspection.findings.firstOrNull { it.kind == FindingKind.NON_HTTP_SCHEME } ?: return null
    return NonWeb(scheme = finding.evidence.removeSuffix(":"), dangerous = finding.severity == Severity.DANGER)
}

/** The host of an http(s) link the engine already normalised (ASCII, percent-encoded). */
private fun hostOf(url: String): String? = runCatching { URI(url).host }.getOrNull()
