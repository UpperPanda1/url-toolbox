package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/** Takes the library out of the app as a file and a file in (ui-build-plan.md §12). */
@Composable
fun LibraryCard(
    state: TransferUiState?,
    onEvent: (TransferEvent) -> Unit,
    windows: FileWindows,
    snackbar: SnackbarHostState,
) {
    if (state == null) return
    SettingsCard(stringResource(R.string.transfer_title)) {
        Column(
            Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Hint(state.line(), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            state.problem?.let { Note(it) }
            Keys(state, onEvent, windows.chooseFile)
        }
    }
    when (val question = state.question) {
        is Question.Export ->
            ExportQuestion(question.contents, onDismiss = { onEvent(TransferEvent.QuestionGone) }) {
                onEvent(TransferEvent.QuestionGone)
                windows.choosePlace()
            }
        is Question.Import ->
            ImportQuestion(question.about, onDismiss = { onEvent(TransferEvent.QuestionGone) }) {
                onEvent(TransferEvent.ImportConfirmed)
            }
        null -> Unit
    }
    state.message?.let { Said(it, snackbar, onEvent) }
}

@Composable
private fun TransferUiState.line(): String =
    stringResource(
        when (doing) {
            Doing.EXPORTING -> R.string.transfer_exporting
            Doing.READING -> R.string.transfer_reading
            Doing.IMPORTING -> R.string.transfer_importing
            null -> if (items == 0) R.string.transfer_empty else R.string.transfer_about
        },
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Keys(
    state: TransferUiState,
    onEvent: (TransferEvent) -> Unit,
    chooseFile: () -> Unit,
) = FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
    if (state.doing != null) {
        Key(stringResource(UiR.string.dialog_cancel)) { onEvent(TransferEvent.Cancelled) }
    } else {
        if (state.items > 0) {
            Key(stringResource(R.string.transfer_export)) { onEvent(TransferEvent.ExportTapped) }
        }
        Key(stringResource(R.string.transfer_import)) {
            onEvent(TransferEvent.ImportTapped)
            chooseFile()
        }
    }
}

@Composable
private fun Key(
    word: String,
    onClick: () -> Unit,
) = PixelButton(onClick) { Text(word) }

@Composable
private fun Note(problem: Problem) {
    val (title, text) =
        when (problem) {
            Problem.NotExported -> R.string.transfer_not_exported to R.string.transfer_not_exported_text
            Problem.NotChecked -> R.string.transfer_not_checked to R.string.transfer_not_checked_text
            Problem.NotWritten -> R.string.transfer_not_written to R.string.transfer_not_written_text
            Problem.NotOpened -> R.string.transfer_not_opened to R.string.transfer_not_opened_text
            Problem.NotOurs -> R.string.transfer_not_ours to R.string.transfer_nothing_imported
            Problem.Damaged -> R.string.transfer_damaged to R.string.transfer_damaged_text
            Problem.Newer -> R.string.transfer_newer to R.string.transfer_newer_text
            Problem.TooBig -> R.string.transfer_too_big to R.string.transfer_nothing_imported
            Problem.NotSaved -> R.string.transfer_not_saved to R.string.transfer_not_saved_text
            Problem.LibraryUnreadable -> R.string.transfer_unreadable_library to R.string.transfer_nothing_imported
            is Problem.NothingToImport -> R.string.transfer_nothing to null
        }
    val why = if (problem is Problem.NothingToImport) problem.about.leftOut().joinToString(" ") else null
    NoteRow(
        stringResource(title),
        why ?: text?.let { stringResource(it) },
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Says what was done, for as long as the reader stays. */
@Composable
private fun Said(
    message: TransferMessage,
    snackbar: SnackbarHostState,
    onEvent: (TransferEvent) -> Unit,
) {
    val text =
        when (val what = message.what) {
            is TransferDone.Exported -> pluralStringResource(R.plurals.transfer_exported, what.items, what.items)
            is TransferDone.Imported -> pluralStringResource(R.plurals.transfer_imported, what.items, what.items)
            is TransferDone.NamesImported ->
                pluralStringResource(R.plurals.transfer_names_imported, what.names, what.names)
            TransferDone.AllHere -> stringResource(R.string.transfer_all_here)
            TransferDone.NoApp -> stringResource(UiR.string.result_no_app)
        }
    LaunchedEffect(message.number) {
        snackbar.showSnackbar(text)
        onEvent(TransferEvent.MessageGone)
    }
}
