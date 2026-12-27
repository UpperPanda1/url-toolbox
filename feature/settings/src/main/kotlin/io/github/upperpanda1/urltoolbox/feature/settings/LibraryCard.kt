package io.github.upperpanda1.urltoolbox.feature.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.annotation.PluralsRes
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
import io.github.upperpanda1.urltoolbox.core.data.transfer.ImportSummary
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryContents
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/** Android's own windows for files. */
class FileWindows(
    /** Asks where a new file goes. */
    val choosePlace: () -> Unit,
    val chooseFile: () -> Unit,
)

/**
 * [FileWindows] that answer to [onEvent]. Belongs to the screen and not to a dialog, so that the answer also arrives
 * when Android ended the app while its window was open.
 */
@Composable
fun rememberFileWindows(onEvent: (TransferEvent) -> Unit): FileWindows {
    // Closing the window is an answer, too: nothing to say about it.
    val newFile =
        rememberLauncherForActivityResult(CreateDocument("application/json")) { place ->
            place?.let { onEvent(TransferEvent.PlaceChosen(it)) }
        }
    val file =
        rememberLauncherForActivityResult(OpenDocument()) { place ->
            place?.let { onEvent(TransferEvent.FileChosen(it)) }
        }
    return FileWindows(
        choosePlace = { newFile.open("url-toolbox-${LocalDate.now()}.json", onEvent) },
        // Every file, because older Android versions don't know what a .json is (M3b plan, F15).
        chooseFile = { file.open(arrayOf("*/*"), onEvent) },
    )
}

private fun <I> ActivityResultLauncher<I>.open(
    input: I,
    onEvent: (TransferEvent) -> Unit,
) = try {
    launch(input)
} catch (_: ActivityNotFoundException) {
    onEvent(TransferEvent.NoApp)
}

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
            Problem.NotWritten -> R.string.transfer_not_written to R.string.transfer_not_written_text
            Problem.NotOpened -> R.string.transfer_not_opened to R.string.transfer_not_opened_text
            Problem.NotOurs -> R.string.transfer_not_ours to R.string.transfer_nothing_imported
            Problem.Damaged -> R.string.transfer_damaged to R.string.transfer_damaged_text
            Problem.Newer -> R.string.transfer_newer to R.string.transfer_newer_text
            Problem.TooBig -> R.string.transfer_too_big to R.string.transfer_nothing_imported
            Problem.NotSaved -> R.string.transfer_not_saved to R.string.transfer_not_saved_text
            is Problem.NothingToImport -> R.string.transfer_nothing to null
        }
    val why = if (problem is Problem.NothingToImport) problem.about.leftOut().joinToString(" ") else null
    NoteRow(
        stringResource(title),
        why ?: text?.let { stringResource(it) },
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ExportQuestion(
    contents: LibraryContents,
    onDismiss: () -> Unit,
    onAct: () -> Unit,
) = AppDialog(
    stringResource(R.string.transfer_export_title),
    stringResource(R.string.transfer_choose_place),
    onAct,
    onDismiss,
) {
    val (items, passwords) = contents
    Sentences(
        if (passwords == 0) {
            pluralStringResource(R.plurals.transfer_export_items, items, items)
        } else {
            val among = pluralStringResource(R.plurals.transfer_passwords, passwords, passwords)
            pluralStringResource(R.plurals.transfer_export_items_and_passwords, items, items, among)
        },
        stringResource(R.string.transfer_export_keys),
    )
}

@Composable
private fun ImportQuestion(
    file: ImportSummary,
    onDismiss: () -> Unit,
    onAct: () -> Unit,
) = AppDialog(
    stringResource(R.string.transfer_import_title),
    stringResource(R.string.transfer_import),
    onAct,
    onDismiss,
) {
    val comesIn =
        listOfNotNull(
            file.added.sentence(R.plurals.transfer_new),
            file.completed.sentence(R.plurals.transfer_completed),
        )
    Sentences(
        file.origin(),
        comesIn.joinToString(" "),
        *file.leftOut().toTypedArray(),
        stringResource(R.string.transfer_own_files),
    )
}

@Composable
private fun ImportSummary.origin(): String {
    val day = exported?.atZone(ZoneId.systemDefault())?.toLocalDate()
    return if (day == null) {
        pluralStringResource(R.plurals.transfer_file, total, total)
    } else {
        val date = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
        pluralStringResource(R.plurals.transfer_file_from, total, total, date)
    }
}

@Composable
private fun ImportSummary.leftOut(): List<String> =
    listOfNotNull(
        expired.sentence(R.plurals.transfer_expired, keptDays ?: 0),
        unreadable.sentence(R.plurals.transfer_unreadable),
    )

/** Null for none: a sentence that says nothing is left out. */
@Composable
private fun Int.sentence(
    @PluralsRes text: Int,
    vararg more: Any,
): String? = if (this == 0) null else pluralStringResource(text, this, this, *more)

@Composable
private fun Sentences(vararg sentences: String) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) { sentences.forEach { Text(it) } }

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
            TransferDone.AllHere -> stringResource(R.string.transfer_all_here)
            TransferDone.NoApp -> stringResource(UiR.string.result_no_app)
        }
    LaunchedEffect(message.number) {
        snackbar.showSnackbar(text)
        onEvent(TransferEvent.MessageGone)
    }
}
