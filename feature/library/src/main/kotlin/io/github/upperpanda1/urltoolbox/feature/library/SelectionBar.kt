package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.QuietWords
import io.github.upperpanda1.urltoolbox.core.ui.result.look
import io.github.upperpanda1.urltoolbox.feature.library.organise.FolderDialog
import io.github.upperpanda1.urltoolbox.feature.library.organise.TagsDialog
import io.github.upperpanda1.urltoolbox.feature.library.organise.TagsDraft

/**
 * What can be done with the selected items, above the tabs, so that the list stays where it is.
 *
 * @param actions copies and shares the items as one text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectionBar(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    actions: LinkActions,
) {
    var choosingFolder by rememberSaveable { mutableStateOf(false) }
    var choosingTags by rememberSaveable { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        // As wide as the column of the list, so that the keys stand below the rows.
        Column(
            Modifier
                .fillMaxWidth()
                .wrapContentWidth()
                .widthIn(max = ScreenSize.maxColumn)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ).padding(horizontal = Spacing.l, vertical = Spacing.xs)
                .testTag("library_selection"),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                PixelButton(onClick = { choosingFolder = true }) { Text(stringResource(R.string.organise_folder)) }
                PixelButton(onClick = { choosingTags = true }) { Text(stringResource(R.string.organise_tags)) }
                PixelButton(onClick = { onEvent(LibraryEvent.DeleteSelected) }) {
                    Text(stringResource(R.string.library_delete))
                }
            }
            val resources = LocalResources.current
            QuietWords {
                val list = { hand: (String) -> Unit ->
                    val text = copyableList(state.selectedItems) { resources.getString(it.look().name) }
                    if (text == null) onEvent(LibraryEvent.ListTooLong) else hand(text)
                }
                QuietAction(stringResource(R.string.library_copy_list)) { list(actions.copy) }
                QuietAction(stringResource(R.string.library_share_list)) { list(actions.share) }
            }
        }
    }
    val items = state.selectedItems
    if (choosingFolder) {
        FolderDialog(
            state.folders,
            current = items.map { it.folder?.id }.toSet(),
            onChoose = { onEvent(LibraryEvent.MoveSelected(it)) },
            onNew = { onEvent(LibraryEvent.MoveSelectedToNew(it)) },
            onDismiss = { choosingFolder = false },
        )
    }
    if (choosingTags) {
        TagsDialog(
            TagsDraft.of(state.tags, items.flatMap { it.tags }.groupingBy { it.id }.eachCount(), items.size),
            onDone = { add, remove -> onEvent(LibraryEvent.TagSelected(add, remove)) },
            onDismiss = { choosingTags = false },
        )
    }
}
