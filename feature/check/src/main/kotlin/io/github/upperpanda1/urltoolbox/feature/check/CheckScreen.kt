package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.ui.CardContext
import io.github.upperpanda1.urltoolbox.core.ui.CleanedCard
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.LinkInput
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.MakeWords
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.ScreenColumn
import io.github.upperpanda1.urltoolbox.core.ui.TakenOutOf
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions

/**
 * The Check tab, wired to its ViewModel. [onOpenLink] returns false when no browser can open it; [onShorten] and
 * [onMakeCode] take a link to the Make tab; [onOpenKeys] leads to the page where the key for VirusTotal is kept.
 */
@Composable
fun CheckRoute(
    onOpenSettings: () -> Unit,
    onOpenLink: (String) -> Boolean,
    onShorten: (String) -> Unit,
    onMakeCode: (String) -> Unit,
    onOpenKeys: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CheckViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CheckScreen(state, viewModel::onEvent, onOpenSettings, onOpenLink, onShorten, onMakeCode, onOpenKeys, modifier)
}

/** The Check screen (ui-build-plan.md §4.12): input, verdict, actions, reasons, cleaned parts, trace, VirusTotal. */
@Composable
fun CheckScreen(
    state: CheckUiState,
    onEvent: (CheckEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLink: (String) -> Boolean,
    onShorten: (String) -> Unit,
    onMakeCode: (String) -> Unit,
    onOpenKeys: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val actions = rememberLinkActions(onOpenLink, snackbar)

    Scaffold(
        modifier = modifier.testTag("screen_Check"),
        topBar = { ScreenBar(stringResource(R.string.check_title), onOpenSettings = onOpenSettings) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        ScreenColumn(padding) {
            key(state.handOvers) {
                LinkInput(
                    state.input,
                    folded = state.input.takeIf { state.result is CheckResult.Checked },
                    stringResource(R.string.check_field_label),
                    stringResource(R.string.check_field_placeholder),
                    onChange = { onEvent(CheckEvent.InputChanged(it)) },
                )
            }
            when (val result = state.result) {
                CheckResult.Empty ->
                    LinkyMessage(
                        stringResource(R.string.check_empty_title),
                        stringResource(R.string.check_empty_hint),
                    )
                CheckResult.NoLink ->
                    Text(stringResource(R.string.check_no_link), style = MaterialTheme.typography.bodyLarge)
                is CheckResult.Checked -> Checked(result, state, onEvent, actions, onShorten, onMakeCode, onOpenKeys)
            }
        }
    }

    val inspection = (state.result as? CheckResult.Checked)?.inspection
    if (state.showTracerNote && inspection != null) {
        TracerNote(present(inspection).traceHost.orEmpty(), onEvent)
    }
}

@Composable
private fun Checked(
    result: CheckResult.Checked,
    state: CheckUiState,
    onEvent: (CheckEvent) -> Unit,
    actions: LinkActions,
    onShorten: (String) -> Unit,
    onMakeCode: (String) -> Unit,
    onOpenKeys: () -> Unit,
) {
    if (result.partial) {
        Text(stringResource(R.string.check_partial), style = MaterialTheme.typography.bodyMedium)
    }
    if (result.links.size > 1) LinkPicker(result, onEvent)
    val assessment = state.trace.assessment
    val asksAbout = present(result.inspection, assessment).linkForScanners(assessment)?.takeIf { it != state.scan.home }
    val scan = state.scan.about(asksAbout)
    val view = present(result.inspection, assessment, scan.asked?.report, scan.foundReport)
    LinkAnswer(view, actions, Modifier.testTag("check_card")) {
        MakeWords(view, onShorten, onMakeCode)
    }
    Reasons(view.reasons)
    TakenOutOf(view)
    if (view.removed.isNotEmpty()) CleanedCard(view.removed) { onEvent(CheckEvent.PutBack(it)) }
    view.traceHost?.let { host ->
        TraceSection(host, state.trace, onEvent)
    }
    if (asksAbout != null) {
        ScanSection(scan, view.context == CardContext.HidesDestination, onEvent, actions.open, onOpenKeys)
    }
}

@Composable
private fun TracerNote(
    host: String,
    onEvent: (CheckEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(CheckEvent.TracerNoteDismissed) },
        title = { Text(stringResource(R.string.check_note_title)) },
        text = { Text(stringResource(R.string.check_note_body, host)) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(CheckEvent.TracerNoteConfirmed) },
            ) { Text(stringResource(R.string.check_note_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(CheckEvent.TracerNoteDismissed) },
            ) { Text(stringResource(R.string.check_note_cancel)) }
        },
    )
}
