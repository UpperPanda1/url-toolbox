package io.github.upperpanda1.urltoolbox.feature.shortener

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date

/**
 * The button, and what stands in its way (ui-build-plan.md §6.4). A problem of the last try is above the button; what
 * would make another try pointless takes the button's place.
 *
 * @param careful the link has a warning, so the button is worded and drawn like "Open anyway".
 */
@Composable
internal fun SendPart(
    state: ShortenUiState,
    link: String,
    careful: Boolean,
    onEvent: (ShortenEvent) -> Unit,
    onOpenKeys: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        val step = state.step
        val hold = holdOf(state.service, link, state.ending, state.restsUntil, state.withKey)
        when {
            step is ShortenStep.Sending -> {
                Text(
                    stringResource(R.string.shorten_sending, step.service.host),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                PixelButton(onClick = { onEvent(ShortenEvent.Cancelled) }) {
                    Text(stringResource(R.string.shorten_cancel))
                }
            }
            hold is Hold.NeedsKey -> NeedsKey(hold.service, onOpenKeys)
            hold != null -> Note(hold.asText())
            else -> {
                val problem = (step as? ShortenStep.Form)?.problem
                problem?.let { ProblemNote(it, state.service) }
                val label = if (careful) R.string.shorten_send_anyway else R.string.shorten_send
                PixelButton(
                    onClick = { onEvent(ShortenEvent.Shorten(state.service)) },
                    modifier = Modifier.testTag("shorten_send"),
                    style = if (careful) PixelButtonStyle.Outlined else PixelButtonStyle.Filled,
                ) { Text(stringResource(label, state.service.host)) }
                if (problem.isAboutKey()) {
                    QuietAction(stringResource(R.string.shorten_change_key), onClick = onOpenKeys)
                }
            }
        }
    }
}

/** The way to a key, in the place of a button that could do nothing. */
@Composable
private fun NeedsKey(
    service: ShortenerId,
    onOpenKeys: () -> Unit,
) {
    Note(stringResource(R.string.shorten_key_missing, service.host), stringResource(R.string.shorten_key_missing_text))
    PixelButton(onClick = onOpenKeys, style = PixelButtonStyle.Tonal) {
        Text(stringResource(R.string.shorten_add_key))
    }
}

@Composable
private fun ProblemNote(
    problem: Problem,
    service: ShortenerId,
) = when (problem) {
    is Problem.Answer -> Note(problem.outcome.asText(service), problem.outcome.detail())
    Problem.KeyUnreadable ->
        Note(stringResource(R.string.shorten_key_unreadable, service.host), stringResource(R.string.shorten_key_again))
}

@Composable
internal fun Note(
    title: String,
    detail: String? = null,
) = NoteRow(title, detail, Modifier.testTag("shorten_problem").semantics { liveRegion = LiveRegionMode.Polite })

@Composable
private fun Hold.asText(): String =
    when (this) {
        is Hold.NeedsKey -> stringResource(R.string.shorten_key_missing, service.host)
        is Hold.TooLong -> stringResource(R.string.shorten_too_long, service.host)
        is Hold.EndingDoesNotFit ->
            stringResource(R.string.shorten_ending_does_not_fit, service.host, rule.asText())
        is Hold.Resting -> stringResource(R.string.shorten_resting, service.host, until.asTime())
    }

@Composable
private fun ShortenOutcome.asText(service: ShortenerId): String =
    when (this) {
        ShortenOutcome.EndingUnavailable -> stringResource(R.string.shorten_ending_unavailable)
        is ShortenOutcome.LinkRefused -> stringResource(R.string.shorten_refused, service.host)
        ShortenOutcome.KeyRefused -> stringResource(R.string.shorten_key_refused, service.host)
        is ShortenOutcome.Unreachable ->
            stringResource(if (timedOut) R.string.shorten_timed_out else R.string.shorten_unreachable, service.host)
        // Made and Busy never get here: one is a result, the other a rest.
        ShortenOutcome.ServiceDown, is ShortenOutcome.Busy, is ShortenOutcome.Made ->
            stringResource(R.string.shorten_down, service.host)
    }

@Composable
private fun ShortenOutcome.detail(): String? =
    when (this) {
        // The service's own words, which come from the network: hidden characters are shown, not obeyed.
        is ShortenOutcome.LinkRefused -> message?.let(::revealHidden)
        ShortenOutcome.KeyRefused -> stringResource(R.string.shorten_key_refused_text)
        else -> null
    }

/** In the phone's own form, rounded up, so that at the time shown it really works again. */
@Composable
private fun Instant.asTime(): String {
    val minute = truncatedTo(ChronoUnit.MINUTES).let { if (it < this) it.plus(1, ChronoUnit.MINUTES) else it }
    return DateFormat.getTimeFormat(LocalContext.current).format(Date.from(minute))
}
