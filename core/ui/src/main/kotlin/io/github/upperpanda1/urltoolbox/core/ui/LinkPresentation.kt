package io.github.upperpanda1.urltoolbox.core.ui

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.RemovedParam
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.ServiceCode
import io.github.upperpanda1.urltoolbox.core.payload.serviceCode
import io.github.upperpanda1.urltoolbox.core.url.finding
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.webHostOf
import io.github.upperpanda1.urltoolbox.core.url.with
import io.github.upperpanda1.urltoolbox.core.url.withNewSite

/** How the screen offers to open the link (ui-build-plan.md §4.12). */
enum class OpenAction {
    /** A filled Open button: the verdict is okay or better. */
    Open,

    /** An outlined Open anyway button: the destination is unknown, or the verdict is caution or danger. */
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

/** The one line under the link on the card, when the verdict's word needs one. */
enum class CardContext {
    /** A short link that hasn't been traced to a page. */
    HidesDestination,

    /** The trace ended on a page that may send the browser on by itself. */
    MaySendOn,

    /** `mailto:` and the like. */
    NotWeb,

    /** `javascript:` and the like. */
    Dangerous,

    /** The engine's safety net stopped the check. */
    Incomplete,

    /** The warning is from an earlier check, by a trace or a scanner; offline there is no reason for it. */
    Remembered,
}

/**
 * What one checked link shows, on the Check screen and in a scan's result (ui-build-plan.md §4.12, §5.4).
 *
 * @property cardUrl the link on the card: the destination when it was unwrapped or traced to a page, else the
 *   link as found. What it has beyond [actionLink] is crossed out.
 * @property actionLink what Open, Copy and Share use: the cleaned destination when traced, else the
 *   cleaned link; for a non-web link, the link as written (copied as text only).
 * @property traceHost the host a trace would contact first, or null when the link can't be traced.
 * @property shortenLink what "Shorten" hands over, [actionLink], or null when no service could shorten it.
 * @property saidOnCard reasons that aren't in [reasons], because the line on the card says the same.
 * @property codeLink what "Make QR code" hands over, [actionLink], or null for a link that can run code.
 */
data class LinkView(
    val verdict: Verdict,
    val cardUrl: String,
    val cardDomain: String?,
    val context: CardContext?,
    val actionLink: String,
    val open: OpenAction,
    val reasons: List<Reason>,
    val removed: List<RemovedParam>,
    val unwrappedFromHost: String?,
    val traceHost: String?,
    val shortenLink: String?,
    val codeLink: String?,
    val nonWeb: NonWeb?,
    val saidOnCard: List<Reason> = emptyList(),
)

/**
 * @param assessment what a finished trace found; null when the link hasn't been traced.
 * @param report what security scanners say about the link this gives as [LinkView.actionLink]; null when nobody asked.
 * @param foundReport what they say about the link as found, when a trace has led to another page.
 */
fun present(
    inspection: UrlInspection,
    assessment: TraceAssessment? = null,
    report: LinkReport? = null,
    foundReport: LinkReport? = null,
): LinkView {
    val url = requireNotNull(inspection.url) { "present() needs an inspection that found a link" }
    val offlineVerdict = requireNotNull(inspection.verdict)
    val nonWeb = nonWebOf(inspection)
    val destination = assessment?.destination
    val destinationInspection = assessment?.hopInspections?.lastOrNull()?.takeIf { destination != null }
    val scanners =
        listOfNotNull(report.asReason(host = null), foundReport.asReason(inspection.unicodeHost))
    val checked =
        when {
            assessment == null -> offlineVerdict
            // A clean page can lift "it's a short link" but never a warning about the link as found.
            destination != null && offlineVerdict < Verdict.CAUTION -> assessment.verdict
            // Stopped early: a trace can add a warning but never improve the offline answer.
            else -> maxOf(offlineVerdict, assessment.verdict, compareBy { it.ordinal })
        }
    val verdict = scanners.fold(checked) { verdict, reason -> verdict.with(reason.finding) }
    // Nothing about a mailto: link was checked, so it gets neither the green card nor a warning.
    val shown = if (nonWeb != null && verdict < Verdict.CAUTION) Verdict.UNKNOWN else verdict
    val actionLink = destinationInspection?.cleanedUrl ?: inspection.cleanedUrl ?: url
    val (reasons, saidOnCard) =
        (reasonsOf(inspection, assessment) + scanners).apartFromTheCard(shown, isFound = destination != null)
    return LinkView(
        verdict = shown,
        cardUrl = destination ?: inspection.cleanedUrl.takeIf { inspection.unwrappedFrom != null } ?: url,
        cardDomain = destinationInspection?.registrableDomain ?: inspection.registrableDomain,
        context = contextOf(shown, inspection, nonWeb, assessment),
        actionLink = actionLink,
        open =
            when {
                nonWeb != null -> OpenAction.None
                verdict <= Verdict.LOOKS_OKAY -> OpenAction.Open
                else -> OpenAction.OpenAnyway
            },
        reasons =
            reasons
                .withoutRepeats()
                .sortedByDescending { it.finding.severity },
        removed = inspection.removedParams,
        unwrappedFromHost = inspection.unwrappedFrom?.let(::webHostOf),
        // A private address is never contacted, so a trace isn't offered.
        traceHost =
            inspection.cleanedUrl
                ?.takeIf { inspection.findings.none { it.kind == FindingKind.PRIVATE_ADDRESS } }
                ?.let(::webHostOf),
        shortenLink = actionLink.takeIf { (destinationInspection ?: inspection).shortenBlock() == null },
        codeLink = actionLink.takeUnless { nonWeb?.dangerous == true },
        nonWeb = nonWeb,
        saidOnCard = saidOnCard,
    )
}

/**
 * A saved link with the verdict it had [then]. A trace or a security scanner may have found what an offline check never
 * can, so a warning stays, and with it "Open anyway". An old verdict never makes today's better.
 */
fun LinkView.rememberedAs(then: Verdict?): LinkView {
    if (then == null || then < Verdict.CAUTION || then <= verdict) return this
    return copy(
        verdict = then,
        context = CardContext.Remembered,
        open = if (open == OpenAction.None) open else OpenAction.OpenAnyway,
    )
}

/**
 * With sites that were registered only days ago, as their registers say. One of them makes the link a caution, or,
 * when it imitates another, a danger.
 */
fun LinkView.withNewSites(new: List<Finding>): LinkView {
    if (new.isEmpty()) return this
    val beside = reasons.map { it.finding }
    val worse = new.fold(verdict) { verdict, site -> verdict.withNewSite(site, beside) }
    // A warning takes the place of the line on the card, so what that said becomes a reason.
    val said = if (worse == verdict) emptyList() else saidOnCard
    return copy(
        verdict = worse,
        context = context.takeIf { worse == verdict },
        open = if (open == OpenAction.None) open else OpenAction.OpenAnyway,
        reasons =
            (reasons + said + new.map { Reason(it, host = null, registrableDomain = null) })
                .sortedByDescending { it.finding.severity },
    )
}

/** @param host of the link it is about, when that isn't the one on the card. */
private fun LinkReport?.asReason(host: String?): Reason? =
    this?.finding()?.let { Reason(it, host, registrableDomain = null) }

/** Two findings that would tell the reader the same thing become the clearer one; the home network comes first. */
private fun List<Reason>.withoutRepeats(): List<Reason> {
    fun has(kind: FindingKind) = any { it.finding.kind == kind }
    val covered =
        setOfNotNull(
            FindingKind.IP_LITERAL_HOST.takeIf { has(FindingKind.PRIVATE_ADDRESS) },
            FindingKind.FAKE_ENDING.takeIf { has(FindingKind.BRAND_IN_SUBDOMAIN) },
        )
    return filterNot {
        it.finding.kind in covered
    }.sortedByDescending { it.finding.kind == FindingKind.PRIVATE_ADDRESS }
}

/**
 * The reasons to list, and those that the card itself gives by its line: that the destination is hidden. Once a trace
 * [isFound] it, the card shows it and nobody has to be told.
 */
private fun List<Reason>.apartFromTheCard(
    verdict: Verdict,
    isFound: Boolean,
): Pair<List<Reason>, List<Reason>> {
    val (hidden, others) = partition { it.finding.kind in HIDDEN_DESTINATION }
    return when {
        isFound -> others to emptyList()
        verdict == Verdict.UNKNOWN -> others to hidden
        else -> this to emptyList()
    }
}

private val HIDDEN_DESTINATION =
    setOf(FindingKind.KNOWN_SHORTENER, FindingKind.SCRIPT_REDIRECT, FindingKind.NON_HTTP_SCHEME)

private fun contextOf(
    verdict: Verdict,
    inspection: UrlInspection,
    nonWeb: NonWeb?,
    assessment: TraceAssessment?,
): CardContext? =
    when {
        nonWeb?.dangerous == true -> CardContext.Dangerous
        // One that lets another device in is still no web link, but its reason says what matters.
        nonWeb != null -> CardContext.NotWeb.takeIf { verdict == Verdict.UNKNOWN }
        inspection.findings.any { it.kind == FindingKind.CHECK_INCOMPLETE } -> CardContext.Incomplete
        verdict != Verdict.UNKNOWN -> null
        assessment?.result?.stop in ENDS_ON_A_PAGE -> CardContext.MaySendOn
        else -> CardContext.HidesDestination
    }

private val ENDS_ON_A_PAGE = setOf(TraceStop.Destination, TraceStop.NeedsCookies, TraceStop.ScriptRedirect)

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

/**
 * Whether "Make QR code" is offered for a scanned code. Not for the number under a barcode, which means nothing in a
 * QR code, not for a secret or somebody's ticket, and not to pass on what would harm the next one: what can run code,
 * forwards calls or pays to an account that can't be right.
 *
 * @param inspection the check of the link it is or holds.
 */
fun Payload.canBeRemade(inspection: UrlInspection?): Boolean =
    when (this) {
        is Payload.Product, is Payload.BoardingPass, is Payload.LoginKey, is Payload.Esim -> false
        is Payload.Payment -> isSound
        is Payload.Phone -> serviceCode() !is ServiceCode.ForwardsCalls
        else -> inspection?.let(::nonWebOf)?.dangerous != true
    }

private fun nonWebOf(inspection: UrlInspection): NonWeb? {
    if (inspection.cleanedUrl != null) return null
    val finding = inspection.findings.firstOrNull { it.kind == FindingKind.NON_HTTP_SCHEME } ?: return null
    return NonWeb(scheme = finding.evidence.removeSuffix(":"), dangerous = finding.severity == Severity.DANGER)
}
