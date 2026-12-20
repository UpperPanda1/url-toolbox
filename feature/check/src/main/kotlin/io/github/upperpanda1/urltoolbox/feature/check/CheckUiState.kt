package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment

/** Everything the Check screen shows (ui-build-plan.md §4.4). */
data class CheckUiState(
    val input: String = "",
    val result: CheckResult = CheckResult.Empty,
    val trace: TraceState = TraceState.Idle,
    val showTracerNote: Boolean = false,
)

sealed interface CheckResult {
    /** The field is empty. */
    data object Empty : CheckResult

    /** The text holds no link. */
    data object NoLink : CheckResult

    /** A link was found and checked offline. */
    data class Checked(
        val inspection: UrlInspection,
    ) : CheckResult
}

sealed interface TraceState {
    data object Idle : TraceState

    /**
     * @property contacting the host of the request in flight, named on screen (PR-2).
     * @property viaProxy true when a system proxy carries the requests, so only literal addresses are
     *   checked against the private-address guard (url-safety-engine.md §4).
     */
    data class Running(
        val hops: List<Hop>,
        val contacting: String,
        val viaProxy: Boolean,
    ) : TraceState

    data class Done(
        val assessment: TraceAssessment,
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

    data object TraceRequested : CheckEvent

    data object TracerNoteConfirmed : CheckEvent

    data object TracerNoteDismissed : CheckEvent

    data object TraceCancelled : CheckEvent
}
