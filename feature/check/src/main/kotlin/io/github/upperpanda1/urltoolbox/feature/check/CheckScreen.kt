package io.github.upperpanda1.urltoolbox.feature.check

import android.content.ClipData
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.art.Linky
import io.github.upperpanda1.urltoolbox.core.designsystem.art.LinkyPose
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.VerdictCard
import kotlinx.coroutines.launch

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

/** The Check screen (ui-build-plan.md §4.3): input, verdict, actions, reasons, cleaned parts, trace. */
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
    val actions = rememberLinkActions(onEvent, onOpenLink, snackbar)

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
                InputRow(state.input, onEvent, actions.paste)
                when (val result = state.result) {
                    CheckResult.Empty -> EmptyState()
                    CheckResult.NoLink ->
                        Text(stringResource(R.string.check_no_link), style = MaterialTheme.typography.bodyLarge)
                    is CheckResult.Checked -> Checked(result.inspection, state.trace, onEvent, actions)
                }
            }
        }
    }

    val inspection = (state.result as? CheckResult.Checked)?.inspection
    if (state.showTracerNote && inspection != null) {
        TracerNote(present(inspection, state.trace).traceHost.orEmpty(), onEvent)
    }
}

/** Open, Copy, Share and Paste, with the snackbars that report on them. */
@Composable
private fun rememberLinkActions(
    onEvent: (CheckEvent) -> Unit,
    onOpenLink: (String) -> Boolean,
    snackbar: SnackbarHostState,
): LinkActions {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val copied = stringResource(R.string.check_copied)
    val noBrowser = stringResource(R.string.check_no_browser)
    val copyLabel = stringResource(R.string.check_copy)

    fun copy(text: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text)))
            // Android 13 and later confirm a copy themselves; a second message would repeat it.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) snackbar.showSnackbar(copied)
        }
    }
    return LinkActions(
        open = { link ->
            if (!onOpenLink(link)) {
                scope.launch {
                    if (snackbar.showSnackbar(noBrowser, actionLabel = copyLabel) ==
                        SnackbarResult.ActionPerformed
                    ) {
                        copy(link)
                    }
                }
            }
        },
        copy = ::copy,
        share = { link ->
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
            context.startActivity(Intent.createChooser(send, null))
        },
        paste = {
            scope.launch {
                val text =
                    clipboard
                        .getClipEntry()
                        ?.clipData
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(
                            0,
                        )?.coerceToText(context)
                if (!text.isNullOrBlank()) onEvent(CheckEvent.InputChanged(text.toString()))
            }
        },
    )
}

private class LinkActions(
    val open: (String) -> Unit,
    val copy: (String) -> Unit,
    val share: (String) -> Unit,
    val paste: () -> Unit,
)

@Composable
private fun InputRow(
    input: String,
    onEvent: (CheckEvent) -> Unit,
    onPaste: () -> Unit,
) {
    val focus = LocalFocusManager.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = input,
            onValueChange = { onEvent(CheckEvent.InputChanged(it)) },
            modifier = Modifier.weight(1f).testTag("check_input"),
            label = { Text(stringResource(R.string.check_field_label)) },
            placeholder = { Text(stringResource(R.string.check_field_placeholder)) },
            textStyle = UrlTextStyle,
            maxLines = MAX_INPUT_LINES,
            trailingIcon = {
                if (input.isNotEmpty()) {
                    IconButton(onClick = { onEvent(CheckEvent.InputChanged("")) }) {
                        Icon(PixelIcons.Close, contentDescription = stringResource(R.string.check_clear))
                    }
                }
            },
            keyboardOptions =
                KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        FilledTonalButton(onClick = onPaste) { Text(stringResource(R.string.check_paste)) }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(top = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Linky(LinkyPose.Sleepy, size = EMPTY_LINKY_SIZE)
        Text(
            stringResource(R.string.check_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.check_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Checked(
    inspection: UrlInspection,
    trace: TraceState,
    onEvent: (CheckEvent) -> Unit,
    actions: LinkActions,
) {
    val view = present(inspection, trace)
    val nonWeb = view.nonWeb
    VerdictCard(
        verdict = view.verdict,
        url = view.cardUrl,
        registrableDomain = view.cardDomain,
        word = if (nonWeb != null && !nonWeb.dangerous) stringResource(R.string.check_not_web_word) else null,
        message =
            when {
                nonWeb?.dangerous == true -> stringResource(R.string.check_dangerous_message)
                nonWeb != null -> stringResource(R.string.check_not_web_message, nonWeb.scheme)
                view.findings.any { it.kind == FindingKind.CHECK_INCOMPLETE } ->
                    stringResource(
                        R.string.check_incomplete_message,
                    )
                else -> null
            },
        goesTo = view.goesTo,
        goesToDomain = view.goesToDomain,
    )
    ActionRow(view, actions)
    Reasons(view.findings, inspection)
    if (view.removed.isNotEmpty() || view.unwrappedFromHost != null) Cleaned(view, onEvent)
    view.traceHost?.let { host -> TraceSection(host, trace, onEvent) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionRow(
    view: CheckView,
    actions: LinkActions,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        when (view.open) {
            OpenAction.Open ->
                Button(
                    onClick = { actions.open(view.actionLink) },
                ) { Text(stringResource(R.string.check_open)) }
            OpenAction.OpenAnyway ->
                OutlinedButton(
                    onClick = { actions.open(view.actionLink) },
                ) { Text(stringResource(R.string.check_open_anyway)) }
            OpenAction.None -> Unit
        }
        val copyText = if (view.nonWeb?.dangerous == true) R.string.check_copy_text else R.string.check_copy
        OutlinedButton(onClick = { actions.copy(view.actionLink) }) { Text(stringResource(copyText)) }
        if (view.nonWeb == null) {
            OutlinedButton(onClick = { actions.share(view.actionLink) }) { Text(stringResource(R.string.check_share)) }
        }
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

private val WIDE_SCREEN = 600.dp
private val MAX_COLUMN_WIDTH = 640.dp
private val EMPTY_LINKY_SIZE = 96.dp
private const val MAX_INPUT_LINES = 4
