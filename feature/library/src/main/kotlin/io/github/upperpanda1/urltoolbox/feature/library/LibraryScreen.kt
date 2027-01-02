package io.github.upperpanda1.urltoolbox.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.picture.rememberPictureActions
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.feature.library.organise.InThisRun
import io.github.upperpanda1.urltoolbox.feature.library.organise.OrganiseCard

/** The Library tab, wired to its ViewModel. */
@Composable
fun LibraryRoute(
    onOpenSettings: () -> Unit,
    onScan: () -> Unit,
    navigation: ResultNavigation,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(state, viewModel::onEvent, onOpenSettings, onScan, navigation, modifier) { OrganiseCard(it) }
}

/**
 * Everything saved, by day, folder or tag (ui-build-plan.md §5.5, §9).
 *
 * @param organise the card for label, folder and tags of the item with this id.
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onScan: () -> Unit,
    navigation: ResultNavigation,
    modifier: Modifier = Modifier,
    organise: @Composable (Long) -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val pictures = rememberPictureActions(snackbar)
    val actions = rememberLinkActions(navigation.openLink, snackbar)
    Messages(state.message, snackbar, onEvent)
    val selecting = state.selected.isNotEmpty()
    val focus = LocalFocusManager.current
    // The keyboard of the search would cover the keys.
    LaunchedEffect(selecting) { if (selecting) focus.clearFocus() }
    BackHandler(enabled = selecting || state.opened != null) {
        onEvent(if (selecting) LibraryEvent.SelectionEnded else LibraryEvent.PlaceLeft)
    }
    Scaffold(
        modifier = modifier.testTag("screen_Library"),
        topBar = { Bar(state, onOpenSettings, onEvent) },
        bottomBar = { if (selecting) InThisRun("selection") { SelectionBar(state, onEvent, actions) } },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding -> LibraryContent(state, onEvent, onScan, padding) }
    state.open?.let {
        // Or the next item's code would fill the screen by itself, because that of another did.
        InThisRun(it.item.id) { OpenedItem(it, navigation, pictures, snackbar, onEvent) { organise(it.item.id) } }
    }
}

/** What people type is never set in the pixel font of this bar, so it says "Folder" and not which. */
@Composable
private fun Bar(
    state: LibraryUiState,
    onOpenSettings: () -> Unit,
    onEvent: (LibraryEvent) -> Unit,
) {
    val leave = { onEvent(LibraryEvent.PlaceLeft) }
    val count = state.selected.size
    when {
        count > 0 ->
            ScreenBar(
                pluralStringResource(R.plurals.library_selected, count, count),
                onClose = { onEvent(LibraryEvent.SelectionEnded) },
            )
        state.opened == null -> ScreenBar(stringResource(R.string.library_title), onOpenSettings = onOpenSettings)
        state.opened is OpenPlace.OfTag -> ScreenBar(stringResource(R.string.library_tag), onBack = leave)
        else -> ScreenBar(stringResource(R.string.organise_folder), onBack = leave)
    }
}

/** Undo instead of a question before deleting (ui-ux.md §6). Another message replaces the offer. */
@Composable
private fun Messages(
    message: LibraryMessage?,
    snackbar: SnackbarHostState,
    onEvent: (LibraryEvent) -> Unit,
) {
    val text = message?.what?.text() ?: return
    val undo = stringResource(R.string.library_undo).takeIf { message.undoable }
    LaunchedEffect(message.number) {
        val answer = snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Long)
        onEvent(if (answer == SnackbarResult.ActionPerformed) LibraryEvent.Undo else LibraryEvent.MessageGone)
    }
}

@Composable
private fun Happened.text(): String =
    when (this) {
        is Happened.Deleted ->
            if (count ==
                1
            ) {
                stringResource(R.string.library_deleted)
            } else {
                pluralStringResource(R.plurals.library_deleted_some, count, count)
            }
        is Happened.Moved ->
            if (folder == null) {
                pluralStringResource(R.plurals.library_taken_out, count, count) + goes(goAfterDays)
            } else {
                pluralStringResource(R.plurals.library_moved, count, count, folder)
            }
        is Happened.TagsChanged -> stringResource(R.string.library_tags_changed) + goes(goAfterDays)
        Happened.ListTooLong -> stringResource(R.string.library_list_too_long)
        Happened.NotSaved -> stringResource(R.string.organise_failed)
    }

/** Another sentence, when some scans are only ordinary history now. */
@Composable
private fun goes(afterDays: Int?): String =
    afterDays?.let { ". " + pluralStringResource(R.plurals.library_not_kept, it, it) }.orEmpty()
