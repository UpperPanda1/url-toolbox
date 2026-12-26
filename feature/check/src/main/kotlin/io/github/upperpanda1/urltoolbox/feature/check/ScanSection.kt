package io.github.upperpanda1.urltoolbox.feature.check

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import java.util.Date

/**
 * What other security scanners know about the link (ui-build-plan.md §11). Folded for those without a key, so it
 * costs them one line.
 *
 * @param shortLink where the link leads isn't known, so asking about it says little.
 */
@Composable
internal fun ScanSection(
    scan: ScanUi,
    shortLink: Boolean,
    onEvent: (CheckEvent) -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenKeys: () -> Unit,
) {
    // Nothing before it is known whether there is a key: the card would open or fold by itself a moment later.
    val hasKey = scan.hasKey ?: return
    // By key: what was folded without one is a card of its own, and one that was just added opens.
    key(hasKey) {
        var expanded by rememberSaveable { mutableStateOf(hasKey) }
        FoldCard(stringResource(R.string.check_scan_title), expanded, onToggle = { expanded = !expanded }) {
            Column(
                Modifier.padding(end = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                if (hasKey) Scan(scan, shortLink, onEvent, onOpenLink, onOpenKeys) else NeedsKey(onOpenKeys)
            }
        }
    }
}

@Composable
private fun NeedsKey(onOpenKeys: () -> Unit) {
    ScanLine(stringResource(R.string.check_scan_what))
    ScanLine(stringResource(R.string.check_scan_needs_key))
    ScanKey(R.string.check_scan_add_key, onOpenKeys)
}

@Composable
private fun Scan(
    scan: ScanUi,
    shortLink: Boolean,
    onEvent: (CheckEvent) -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenKeys: () -> Unit,
) {
    when (val step = scan.asked?.step) {
        ScanStep.Asking -> Open(R.string.check_scan_asking, onEvent)
        ScanStep.Scanning -> Open(R.string.check_scan_running, onEvent)
        ScanStep.NotReady -> {
            StateLine(stringResource(R.string.check_scan_not_ready))
            LookUp(scan.rest, onEvent)
        }
        ScanStep.KeyUnreadable -> {
            ScanNote(R.string.check_scan_key_unreadable, R.string.check_scan_key_again)
            ScanKey(R.string.check_scan_add_key, onOpenKeys)
        }
        is ScanStep.Answered -> Answer(step.answer, scan.rest, onEvent, onOpenLink, onOpenKeys)
        null -> {
            if (scan.rest == null) {
                ScanLine(stringResource(if (shortLink) R.string.check_scan_short_link else R.string.check_scan_what))
                Small(stringResource(R.string.check_scan_public))
            }
            LookUp(scan.rest, onEvent)
        }
    }
}

@Composable
private fun Answer(
    answer: ScanAnswer,
    rest: ScanRest?,
    onEvent: (CheckEvent) -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenKeys: () -> Unit,
) {
    when (answer) {
        is ScanAnswer.Report -> Report(answer.report, rest, onEvent, onOpenLink)
        ScanAnswer.NoReport -> {
            StateLine(stringResource(R.string.check_scan_no_report))
            ScanLine(stringResource(R.string.check_scan_visits))
            if (rest ==
                null
            ) {
                ScanKey(R.string.check_scan_send_in) { onEvent(CheckEvent.ScanRequested) }
            } else {
                Resting(rest)
            }
        }
        ScanAnswer.KeyRefused -> {
            ScanNote(R.string.check_scan_key_refused, R.string.check_scan_key_refused_text)
            LookUp(rest, onEvent)
            QuietAction(stringResource(R.string.check_scan_change_key), onClick = onOpenKeys)
        }
        ScanAnswer.LinkRefused -> ScanNote(R.string.check_scan_link_refused)
        is ScanAnswer.Unreachable -> {
            ScanNote(if (answer.timedOut) R.string.check_scan_timed_out else R.string.check_scan_unreachable)
            LookUp(rest, onEvent)
        }
        // Busy never gets here, it is a rest; neither does Scanning, which is a step.
        ScanAnswer.ServiceDown, is ScanAnswer.Busy, is ScanAnswer.Scanning -> {
            ScanNote(R.string.check_scan_down)
            LookUp(rest, onEvent)
        }
    }
}

@Composable
private fun Report(
    report: LinkReport,
    rest: ScanRest?,
    onEvent: (CheckEvent) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    StateLine(
        when (report.flagged) {
            0 -> stringResource(R.string.check_scan_none, "${report.scanners}")
            1 -> stringResource(R.string.check_scan_one, "${report.scanners}")
            else -> stringResource(R.string.check_scan_flagged, "${report.flagged}", "${report.scanners}")
        },
    )
    report.scannedAt?.let {
        val date = DateFormat.getLongDateFormat(LocalContext.current).format(Date.from(it))
        Small(stringResource(R.string.check_scan_date, date))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        report.page?.let { page ->
            QuietAction(stringResource(R.string.check_scan_see_report)) { onOpenLink(page) }
        }
        if (rest == null) {
            QuietAction(stringResource(R.string.check_scan_again)) { onEvent(CheckEvent.ScanRequested) }
        }
    }
    rest?.let { Resting(it) }
}

/** A question that isn't answered yet. */
@Composable
private fun Open(
    @StringRes state: Int,
    onEvent: (CheckEvent) -> Unit,
) {
    StateLine(stringResource(state))
    PixelButton(onClick = { onEvent(CheckEvent.ScanCancelled) }) { Text(stringResource(R.string.check_scan_cancel)) }
}

/** The key that asks, or why there is none for a while. */
@Composable
private fun LookUp(
    rest: ScanRest?,
    onEvent: (CheckEvent) -> Unit,
) {
    if (rest == null) ScanKey(R.string.check_scan_look_up) { onEvent(CheckEvent.LookUpRequested) } else Resting(rest)
}
