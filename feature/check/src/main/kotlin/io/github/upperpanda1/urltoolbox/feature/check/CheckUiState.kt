package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.CardContext
import io.github.upperpanda1.urltoolbox.core.ui.LinkView
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberedAs
import io.github.upperpanda1.urltoolbox.core.ui.withNewSites
import io.github.upperpanda1.urltoolbox.core.url.finding
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment

/**
 * Everything the Check screen shows (ui-build-plan.md §4.4).
 *
 * @property handOvers how many texts came from other screens and apps. A new one folds the field, whatever state it
 *   was left in.
 */
data class CheckUiState(
    val input: String = "",
    val result: CheckResult = CheckResult.Empty,
    val trace: TraceState = TraceState.Idle,
    val showTracerNote: Boolean = false,
    val handOvers: Int = 0,
    val scan: ScanUi = ScanUi(),
    val age: AgeUi = AgeUi(),
    val kept: KeptState = KeptState(),
)

/**
 * What the screen says about the link: the check with what the trace, VirusTotal and the site's age add to it.
 *
 * @property toKeep what there is to save; null for a link that can run code. It leaves the age out: a site doesn't stay
 *   new, and a saved link would be called new for ever.
 * @property age of the site on the card; null where there is nobody to ask.
 * @property asksAbout the link VirusTotal can be asked about; null for none, as in the home network.
 * @property scan what is known about that link.
 * @property hidesDestination it is a short link that wasn't traced.
 */
internal class Answer(
    val view: LinkView,
    val asksAbout: String?,
    val scan: ScanUi,
    val age: SiteAge?,
    val toKeep: JudgedLink?,
    val hidesDestination: Boolean,
)

/** Null while there is no link. */
internal fun CheckUiState.answer(): Answer? {
    val inspection = (result as? CheckResult.Checked)?.inspection ?: return null
    val assessment = trace.assessment
    val asksAbout = present(inspection, assessment).linkForScanners(assessment)?.takeIf { it != scan.home }
    val about = scan.about(asksAbout)
    val view = present(inspection, assessment, about.asked?.report, about.foundReport)
    // Until VirusTotal has a new answer about this very link, what was found before counts.
    val before = kept.verdict.takeIf { kept.link == view.actionLink && about.asked?.report == null }
    val known = view.rememberedAs(before)
    val site = inspection.siteToAskAbout(assessment)
    // The link as found counts, too: a new site that sends the browser on to a well-known one is still new.
    val newSites = setOfNotNull(site, inspection.siteToAskAbout(null)).mapNotNull { age.answers[it]?.finding(it) }
    return Answer(
        known.withNewSites(newSites),
        asksAbout,
        about,
        age.about(site),
        toKeep = known.codeLink?.let { JudgedLink(it, known.verdict, found = inspection.cleanedUrl) },
        hidesDestination = view.context == CardContext.HidesDestination,
    )
}

sealed interface CheckResult {
    /** The field is empty. */
    data object Empty : CheckResult

    /** The text holds no link. */
    data object NoLink : CheckResult

    /**
     * The links found, checked offline, the most worrying first.
     *
     * @property selected which of [links] the screen shows.
     * @property partial the text was too long to check whole.
     */
    data class Checked(
        val links: List<UrlInspection>,
        val selected: Int = 0,
        val partial: Boolean = false,
    ) : CheckResult {
        val inspection: UrlInspection get() = links[selected]
    }
}

/** A finished hop of a running trace, with the domain to set in bold. */
data class HopOnTheWay(
    val hop: Hop,
    val registrableDomain: String?,
)

sealed interface TraceState {
    /** What a finished trace found, or null before that. */
    val assessment: TraceAssessment? get() = null

    data object Idle : TraceState

    /**
     * @property contacting the host of the request in flight, named on screen (PR-2).
     * @property viaProxy true when a system proxy carries the requests, so only literal addresses are
     *   checked against the private-address guard (url-safety-engine.md §4).
     */
    data class Running(
        val hops: List<HopOnTheWay>,
        val contacting: String,
        val viaProxy: Boolean,
    ) : TraceState

    data class Done(
        override val assessment: TraceAssessment,
        val viaProxy: Boolean,
    ) : TraceState
}

/** What the screen does next, decided by the reader. */
sealed interface CheckEvent {
    data class InputChanged(
        val text: String,
    ) : CheckEvent

    /** Restore one removed tracking part (ui-build-plan.md §4.5). */
    data class PutBack(
        val name: String,
    ) : CheckEvent

    /** Show another of the links in the text. */
    data class LinkSelected(
        val index: Int,
    ) : CheckEvent

    data object TraceRequested : CheckEvent

    data object TracerNoteConfirmed : CheckEvent

    data object TracerNoteDismissed : CheckEvent

    data object TraceCancelled : CheckEvent

    /** Ask VirusTotal what it knows about the link (ui-build-plan.md §11). */
    data object LookUpRequested : CheckEvent

    data object ScanRequested : CheckEvent

    data object ScanCancelled : CheckEvent

    /** Ask the register when [site], the one on the card, was registered (ui-build-plan.md §16). */
    data class AgeRequested(
        val site: String,
    ) : CheckEvent

    data object AgeCancelled : CheckEvent

    /** Save the link to the Library, as the card shows it. */
    data class Keep(
        val link: JudgedLink,
    ) : CheckEvent

    data object KeepFailureShown : CheckEvent
}
