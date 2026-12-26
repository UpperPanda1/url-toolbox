package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.feature.library.organise.NameDialog
import io.github.upperpanda1.urltoolbox.feature.library.organise.NewFolderDialog
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/** Opens the dialogs for folders and tags. */
internal class PlaceActions(
    val newFolder: () -> Unit,
    val rename: () -> Unit,
    val delete: () -> Unit,
)

private enum class PlaceDialog { NewFolder, Rename, Delete }

/** The dialogs of what is on show, and what opens them. */
@Composable
internal fun placeActions(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
): PlaceActions {
    var dialog by rememberSaveable { mutableStateOf<PlaceDialog?>(null) }
    val close = { dialog = null }

    fun finish(event: LibraryEvent) {
        close()
        onEvent(event)
    }
    val opened = state.opened
    val parent = (opened as? OpenPlace.OfFolder)?.folder?.id
    when (dialog) {
        null -> Unit
        PlaceDialog.NewFolder ->
            NewFolderDialog(state.folders, parent, { finish(LibraryEvent.NewFolder(it, parent)) }, close)
        PlaceDialog.Rename -> opened?.let { RenameDialog(state, it, { finish(LibraryEvent.Rename(it)) }, close) }
        PlaceDialog.Delete ->
            opened?.let { DeleteDialog(state, it, { finish(LibraryEvent.DeletePlace) }, close) }
    }
    return PlaceActions(
        newFolder = { dialog = PlaceDialog.NewFolder },
        rename = { dialog = PlaceDialog.Rename },
        delete = { dialog = PlaceDialog.Delete },
    )
}

@Composable
private fun RenameDialog(
    state: LibraryUiState,
    place: OpenPlace,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.library_rename)
    when (place) {
        is OpenPlace.OfFolder -> {
            val folder = place.folder
            val beside = state.folders.map { it.folder }.filter { it.parent == folder.parent && it.id != folder.id }
            val taken = stringResource(R.string.organise_folder_taken)
            NameDialog(title, folder.name, beside.map { it.name }, taken, onRename, onDismiss)
        }
        is OpenPlace.OfTag -> {
            val others = state.tags.map { it.tag }.filter { it.id != place.tag.id }
            val taken = stringResource(R.string.organise_tag_taken)
            NameDialog(title, place.tag.name, others.map { it.name }, taken, onRename, onDismiss)
        }
        OpenPlace.Unsorted -> Unit
    }
}

/** Asks first, because this can't be undone, and because it can make old scans go (data-model.md §5). */
@Composable
private fun DeleteDialog(
    state: LibraryUiState,
    place: OpenPlace,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The name is in the text: titles are in the pixel font, which lacks many alphabets.
    val (title, stays) =
        when (place) {
            is OpenPlace.OfFolder -> {
                val hasFolders = state.folders.any { it.folder.parent?.id == place.folder.id }
                val text = if (hasFolders) R.string.library_delete_folder_deep else R.string.library_delete_folder_text
                stringResource(R.string.library_delete_folder) to stringResource(text, place.folder.name)
            }
            is OpenPlace.OfTag ->
                stringResource(R.string.library_delete_tag) to
                    stringResource(R.string.library_delete_tag_text, place.tag.name)
            OpenPlace.Unsorted -> return
        }
    val goes =
        state.keepDays?.let {
            val plural = if (place is OpenPlace.OfTag) R.plurals.library_tag_kept else R.plurals.library_folder_kept
            pluralStringResource(plural, it, it)
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(listOfNotNull(stays, goes).joinToString("\n\n")) },
        confirmButton = { TextButton(onDelete) { Text(stringResource(R.string.library_delete)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(UiR.string.dialog_cancel)) } },
    )
}
