package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import kotlinx.coroutines.launch
import io.github.upperpanda1.urltoolbox.core.ui.R as LinkR

/** The Check tab, wired to its ViewModel. [onOpenLink] returns false when no browser can open it. */
@Composable
fun CheckRoute(
    onOpenSettings: () -> Unit,
    onOpenLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: CheckViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CheckScreen(state, viewModel::onEvent, onOpenSettings, onOpenLink, modifier)
}

/** The Check screen (ui-build-plan.md §4.12): input, verdict, actions, reasons, cleaned parts, trace. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckScreen(
    state: CheckUiState,
    onEvent: (CheckEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val actions = rememberLinkActions(onOpenLink, snackbar)
    val paste = rememberPaste(onEvent)

    Scaffold(
        modifier = modifier.testTag("screen_Check"),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.check_title), style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(PixelIcons.Settings, contentDescription = stringResource(R.string.check_settings))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val edge = if (maxWidth >= WIDE_SCREEN) Spacing.xl else Spacing.l
            Column(
                Modifier
                    .widthIn(max = MAX_COLUMN_WIDTH)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = edge, vertical = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                CheckInput(state.input, foldable = state.result is CheckResult.Checked, onEvent, paste)
                when (val result = state.result) {
                    CheckResult.Empty ->
                        LinkyMessage(
                            stringResource(R.string.check_empty_title),
                            stringResource(R.string.check_empty_hint),
                        )
                    CheckResult.NoLink ->
                        Text(stringResource(R.string.check_no_link), style = MaterialTheme.typography.bodyLarge)
                    is CheckResult.Checked -> Checked(result, state.trace, onEvent, actions)
                }
            }
        }
    }

    val inspection = (state.result as? CheckResult.Checked)?.inspection
    if (state.showTracerNote && inspection != null) {
        TracerNote(present(inspection).traceHost.orEmpty(), onEvent)
    }
}

/** Puts the clipboard's text in the field, when the reader asks for it. */
@Composable
private fun rememberPaste(onEvent: (CheckEvent) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    return {
        scope.launch {
            val clip = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }
            val text = clip?.getItemAt(0)?.coerceToText(context)
            if (!text.isNullOrBlank()) onEvent(CheckEvent.InputChanged(text.toString()))
        }
    }
}

@Composable
private fun Checked(
    result: CheckResult.Checked,
    trace: TraceState,
    onEvent: (CheckEvent) -> Unit,
    actions: LinkActions,
) {
    if (result.partial) {
        Text(stringResource(R.string.check_partial), style = MaterialTheme.typography.bodyMedium)
    }
    if (result.links.size > 1) LinkPicker(result, onEvent)
    val view = present(result.inspection, trace.assessment)
    LinkAnswer(view, actions, Modifier.testTag("check_card"))
    Reasons(view.reasons)
    view.unwrappedFromHost?.let {
        Text(stringResource(LinkR.string.link_unwrapped, it), style = MaterialTheme.typography.bodyMedium)
    }
    if (view.removed.isNotEmpty()) Cleaned(view.removed, onEvent)
    view.traceHost?.let { host -> TraceSection(host, trace, onEvent) }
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

private val WIDE_SCREEN = 600.dp
private val MAX_COLUMN_WIDTH = 640.dp
