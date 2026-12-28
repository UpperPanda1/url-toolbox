package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.QuietWords
import io.github.upperpanda1.urltoolbox.core.ui.Tile
import io.github.upperpanda1.urltoolbox.core.ui.TileRow

/** The folders that are in none, by name, and what is in no folder. */
internal fun LazyListScope.folders(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    place: PlaceActions,
) {
    if (state.folders.isEmpty()) {
        item(key = "no folders") {
            LinkyMessage(
                stringResource(R.string.library_no_folders_title),
                stringResource(R.string.library_no_folders_hint),
                Modifier.padding(Spacing.l),
            ) {
                PixelButton(place.newFolder, style = PixelButtonStyle.Filled) {
                    Text(stringResource(R.string.organise_new_folder))
                }
            }
        }
        return
    }
    item(key = "new folder") {
        QuietWords(Modifier.padding(horizontal = Spacing.l)) {
            QuietAction(stringResource(R.string.organise_new_folder), onClick = place.newFolder)
        }
    }
    folderRows(state.folders.filter { it.folder.parent == null }, onEvent)
    if (state.unsorted > 0) {
        item(key = "unsorted") {
            TileRow(
                Tile(PixelIcons.Library),
                stringResource(R.string.library_unsorted),
                items(state.unsorted),
                onClick = { onEvent(LibraryEvent.PlaceOpened(Place.Unsorted)) },
            )
        }
    }
}

internal fun LazyListScope.folderRows(
    folders: List<FolderInfo>,
    onEvent: (LibraryEvent) -> Unit,
) = items(folders, key = { "folder ${it.folder.id}" }, contentType = { "group" }) { (folder, items, inside) ->
    val more = if (inside > 0) pluralStringResource(R.plurals.library_folders_in_it, inside, inside) else null
    TileRow(
        Tile(PixelIcons.Folder),
        folder.name,
        listOfNotNull(items(items), more).joinToString(" \u00B7 "),
        onClick = { onEvent(LibraryEvent.PlaceOpened(Place.InFolder(folder.id))) },
        Modifier.animateItem(),
    )
}

internal fun LazyListScope.tags(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
) {
    if (state.tags.isEmpty()) {
        item(key = "no tags") {
            LinkyMessage(
                stringResource(R.string.library_no_tags_title),
                stringResource(R.string.library_no_tags_hint),
                Modifier.padding(Spacing.l),
            )
        }
    }
    items(state.tags, key = { "tag ${it.tag.id}" }, contentType = { "group" }) { (tag, items) ->
        TileRow(
            Tile(PixelIcons.Tag),
            tag.name,
            items(items),
            onClick = { onEvent(LibraryEvent.PlaceOpened(Place.WithTag(tag.id))) },
            Modifier.animateItem(),
        )
    }
}

@Composable
private fun items(count: Int): String =
    if (count == 0) {
        stringResource(R.string.library_no_items)
    } else {
        pluralStringResource(R.plurals.library_items, count, count)
    }
