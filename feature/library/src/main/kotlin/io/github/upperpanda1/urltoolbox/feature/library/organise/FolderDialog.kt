package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow
import io.github.upperpanda1.urltoolbox.feature.library.R

/**
 * Where to put one item or several. A tap chooses and closes, because there is nothing else to say.
 *
 * @param current the folders the items are in, null for none. With more than one, no row is chosen.
 * @param onNew makes a folder with this name and puts them in it.
 */
@Composable
internal fun FolderDialog(
    folders: List<FolderInfo>,
    current: Set<Long?>,
    onChoose: (Long?) -> Unit,
    onNew: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        NewFolderDialog(folders, parent = null, onNew, onDismiss)
        return
    }
    AppDialog(
        stringResource(R.string.organise_folder),
        stringResource(R.string.organise_new_folder),
        onAct = { naming = true },
        onDismiss,
    ) {
        Column(Modifier.selectableGroup()) {
            val only = current.singleOrNull()
            RadioRow(
                stringResource(R.string.organise_no_folder),
                selected = current.size == 1 && only == null,
                edge = Spacing.none,
            ) { onChoose(null) }
            folders.forEach { (folder) ->
                RadioRow(folder.path(), selected = folder.id == only, edge = Spacing.none) { onChoose(folder.id) }
            }
        }
    }
}

/** @param parent the folder it goes in; null for a folder of its own. */
@Composable
internal fun NewFolderDialog(
    folders: List<FolderInfo>,
    parent: Long?,
    onNew: (String) -> Unit,
    onDismiss: () -> Unit,
) = NameDialog(
    stringResource(R.string.organise_new_folder),
    name = "",
    others = folders.map { it.folder }.filter { it.parent?.id == parent }.map { it.name },
    taken = stringResource(R.string.organise_folder_taken),
    onSave = onNew,
    onDismiss,
)

/** "Work › Events" for a folder in a folder. */
@Composable
internal fun Folder.path(): String = parent?.let { stringResource(R.string.organise_path, it.name, name) } ?: name
