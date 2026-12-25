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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.picture.rememberPictureActions
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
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
    Messages(state.message, snackbar, onEvent)
    BackHandler(enabled = state.opened != null) { onEvent(LibraryEvent.PlaceLeft) }
    Scaffold(
        modifier = modifier.testTag("screen_Library"),
        topBar = { Bar(state.opened, onOpenSettings, onLeave = { onEvent(LibraryEvent.PlaceLeft) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding -> LibraryContent(state, onEvent, onScan, padding) }
    state.open?.let { OpenedItem(it, navigation, pictures, snackbar, onEvent) { organise(it.item.id) } }
}

/** What people type is never set in the pixel font of this bar, so it says "Folder" and not which. */
@Composable
private fun Bar(
    opened: OpenPlace?,
    onOpenSettings: () -> Unit,
    onLeave: () -> Unit,
) = when (opened) {
    null -> ScreenBar(stringResource(R.string.library_title), onOpenSettings = onOpenSettings)
    is OpenPlace.OfTag -> ScreenBar(stringResource(R.string.library_tag), onBack = onLeave)
    else -> ScreenBar(stringResource(R.string.organise_folder), onBack = onLeave)
}

/** Undo instead of a question before deleting (ui-ux.md §6). Another message replaces the offer. */
@Composable
private fun Messages(
    message: LibraryMessage?,
    snackbar: SnackbarHostState,
    onEvent: (LibraryEvent) -> Unit,
) {
    val text = message?.what?.text() ?: return
    val undo = stringResource(R.string.library_undo).takeIf { message.what.canBeUndone }
    LaunchedEffect(message.number) {
        val answer = snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Long)
        onEvent(if (answer == SnackbarResult.ActionPerformed) LibraryEvent.Undo else LibraryEvent.MessageGone)
    }
}

private val Happened.canBeUndone: Boolean get() = this != Happened.NotSaved

@Composable
private fun Happened.text(): String =
    when (this) {
        is Happened.Deleted -> stringResource(R.string.library_deleted)
        Happened.NotSaved -> stringResource(R.string.organise_failed)
    }
