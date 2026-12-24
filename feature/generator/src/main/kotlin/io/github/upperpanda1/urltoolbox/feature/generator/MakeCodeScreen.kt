package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.CleanedCard
import io.github.upperpanda1.urltoolbox.core.ui.LinkInput
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.ScreenColumn
import io.github.upperpanda1.urltoolbox.core.ui.VerdictCard
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCodeAnswer
import io.github.upperpanda1.urltoolbox.core.ui.code.caption
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.ui.picture.rememberPictureActions
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter

/**
 * The QR half of the Make tab, wired to its ViewModel.
 *
 * @param header the words that switch between the halves, above everything else in the column.
 */
@Composable
fun MakeCodeRoute(
    onOpenSettings: () -> Unit,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MakeCodeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MakeCodeScreen(state, viewModel::onEvent, onOpenSettings, header, modifier)
}

/** Turns a link or any text into a QR code (ui-build-plan.md §7). */
@Composable
fun MakeCodeScreen(
    state: MakeCodeUiState,
    onEvent: (MakeCodeEvent) -> Unit,
    onOpenSettings: () -> Unit,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val pictures = rememberPictureActions(snackbar)
    SayWhenNotSaved(state.saveFailed, snackbar, onEvent)
    Scaffold(
        modifier = modifier.testTag("screen_Make"),
        topBar = { ScreenBar(stringResource(R.string.make_code_title), onOpenSettings = onOpenSettings) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        ScreenColumn(padding) {
            header()
            LinkInput(
                state.input,
                folded = (state.code as? CodeOnShow.Ready)?.made?.inOneLine(),
                stringResource(R.string.make_code_field_label),
                stringResource(R.string.make_code_field_placeholder),
                lines = true,
                onChange = { onEvent(MakeCodeEvent.InputChanged(it)) },
            )
            when (val code = state.code) {
                CodeOnShow.None ->
                    LinkyMessage(
                        stringResource(R.string.make_code_empty_title),
                        stringResource(R.string.make_code_empty_hint),
                    )
                CodeOnShow.TooLong ->
                    NoteRow(
                        stringResource(R.string.make_code_too_long),
                        stringResource(R.string.make_code_too_long_text),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                is CodeOnShow.Ready -> Ready(code, state, pictures, onEvent)
            }
        }
    }
}

/** What the code says: a link whole, anything else by its first line or name, and never with a password. */
@Composable
private fun MadeCode.inOneLine(): String = if (payload is Payload.Link) text else payload.caption()

@Composable
private fun Ready(
    code: CodeOnShow.Ready,
    state: MakeCodeUiState,
    pictures: PictureActions,
    onEvent: (MakeCodeEvent) -> Unit,
) {
    code.inspection?.let { inspection ->
        val view = present(inspection)
        // Otherwise the card would only repeat the line above it.
        if (view.verdict >= Verdict.CAUTION) {
            VerdictCard(view.verdict, code.made.text, view.cardDomain, Modifier.testTag("make_code_warning"))
            Reasons(view.reasons)
        }
        if (view.removed.isNotEmpty()) CleanedCard(view.removed) { onEvent(MakeCodeEvent.PutBack(it)) }
    }
    MadeCodeAnswer(code.made, state.look, pictures, captioned = false)
    if (code.dense) NoteRow(stringResource(R.string.make_code_dense), text = null)
    LookCard(state.look) { onEvent(MakeCodeEvent.LookChosen(it)) }
    ResultFooter(stringResource(if (state.saved) R.string.make_code_saved else R.string.make_code_not_saved)) {
        if (state.saved) {
            TextButton(onClick = { onEvent(MakeCodeEvent.Another) }) {
                Text(stringResource(R.string.make_code_another))
            }
        } else {
            TextButton(onClick = { onEvent(MakeCodeEvent.Save) }) { Text(stringResource(R.string.make_code_save)) }
        }
    }
}

@Composable
private fun SayWhenNotSaved(
    failed: Boolean,
    snackbar: SnackbarHostState,
    onEvent: (MakeCodeEvent) -> Unit,
) {
    val text = stringResource(R.string.make_code_save_failed)
    LaunchedEffect(failed) {
        if (!failed) return@LaunchedEffect
        snackbar.showSnackbar(text)
        onEvent(MakeCodeEvent.SaveFailureShown)
    }
}
