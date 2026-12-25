package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.WordTabs

/** One column that scrolls as a whole: the words, then items, folders or tags. It ends where the keyboard begins. */
@Composable
internal fun LibraryContent(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onScan: () -> Unit,
    padding: PaddingValues,
) = Box(
    Modifier.fillMaxSize().padding(padding).fitInside(WindowInsetsRulers.Ime.current),
    contentAlignment = Alignment.TopCenter,
) {
    val column = Modifier.widthIn(max = ScreenSize.maxColumn)
    when {
        !state.ready -> Unit
        state.nothingYet -> NothingSaved(onScan)
        else ->
            // Each has its own place in its own list, also after a look into a folder.
            rememberSaveableStateHolder().SaveableStateProvider(state.opened.key() ?: state.word.name) {
                val place = placeActions(state, onEvent)
                LazyColumn(column.fillMaxSize().testTag("library_list")) {
                    if (state.opened == null) {
                        item(key = "words") { Words(state.word, onEvent) }
                        shelf(state, onEvent, onScan, place)
                    } else {
                        item(key = "place") { PlaceHeader(state.opened, place) }
                        inPlace(state, onEvent)
                    }
                }
            }
    }
}

private fun OpenPlace?.key(): String? =
    when (this) {
        null -> null
        is OpenPlace.OfFolder -> "folder ${folder.id}"
        OpenPlace.Unsorted -> "unsorted"
        is OpenPlace.OfTag -> "tag ${tag.id}"
    }

/** What stands under the chosen word. */
private fun LazyListScope.shelf(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onScan: () -> Unit,
    place: PlaceActions,
) = when (state.word) {
    LibraryWord.ALL -> all(state, onEvent, onScan)
    LibraryWord.FOLDERS -> folders(state, onEvent, place)
    LibraryWord.TAGS -> tags(state, onEvent)
}

private fun LazyListScope.all(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onScan: () -> Unit,
) {
    if (state.kinds.isNotEmpty()) item(key = "search") { SearchField(state.typed, onEvent) }
    if (state.kinds.size > 1) item(key = "kind") { KindCard(state.kind, state.kinds, onEvent) }
    val days = state.days ?: return
    when {
        days.isNotEmpty() -> days(state, onEvent)
        // Without items there is no search field either, whatever was typed in it.
        state.answers.isBlank() || state.kinds.isEmpty() -> item(key = "nothing") { NothingSaved(onScan) }
        else ->
            item(key = "nothing") {
                LinkyMessage(
                    stringResource(R.string.library_not_found_title),
                    stringResource(R.string.library_not_found_hint),
                    Modifier.padding(Spacing.l),
                )
            }
    }
}

/** The folders in the open folder, then its items. */
private fun LazyListScope.inPlace(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
) {
    val days = state.days ?: return
    val opened = (state.opened as? OpenPlace.OfFolder)?.folder?.id
    val inside = state.folders.filter { opened != null && it.folder.parent?.id == opened }
    folderRows(inside, onEvent)
    if (days.isEmpty() && inside.isEmpty()) {
        item(key = "nothing") {
            Text(
                stringResource(R.string.library_nothing_in_here),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
        }
    } else {
        days(state, onEvent)
    }
}

@Composable
private fun Words(
    chosen: LibraryWord,
    onEvent: (LibraryEvent) -> Unit,
) = Box(Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = Spacing.s)) {
    WordTabs(
        listOf(R.string.library_all, R.string.library_folders, R.string.organise_tags).map { stringResource(it) },
        chosen.ordinal,
    ) { onEvent(LibraryEvent.WordChosen(LibraryWord.entries[it])) }
}

@Composable
private fun NothingSaved(onScan: () -> Unit) {
    LinkyMessage(
        stringResource(R.string.library_empty_title),
        stringResource(R.string.library_empty_hint),
        Modifier.padding(Spacing.l),
    ) {
        PixelButton(onClick = onScan, style = PixelButtonStyle.Filled) { Text(stringResource(R.string.library_scan)) }
    }
}
