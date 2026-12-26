package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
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
)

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
}
