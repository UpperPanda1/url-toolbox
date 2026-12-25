package io.github.upperpanda1.urltoolbox.feature.library

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.ui.picture.rememberPictureActions
import io.github.upperpanda1.urltoolbox.core.ui.result.MadeCodeSheet
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultSheet
import io.github.upperpanda1.urltoolbox.core.ui.result.ShortLinkSheet
import io.github.upperpanda1.urltoolbox.feature.library.organise.OrganiseCard
import java.util.Date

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
 * Everything saved, by day (ui-build-plan.md §5.5).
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
    OfferUndo(state.deleted, snackbar, onEvent)
    Scaffold(
        modifier = modifier.testTag("screen_Library"),
        topBar = { ScreenBar(stringResource(R.string.library_title), onOpenSettings = onOpenSettings) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val days = state.days
            when {
                days == null -> Unit
                days.isEmpty() -> Empty(onScan)
                else -> Days(days, onEvent, Modifier.widthIn(max = ScreenSize.maxColumn))
            }
        }
    }
    state.open?.let { OpenedItem(it, navigation, pictures, snackbar, onEvent) { organise(it.item.id) } }
}

/** Undo instead of a question before deleting (ui-ux.md §6). Another delete replaces the offer. */
@Composable
private fun OfferUndo(
    deleted: Long?,
    snackbar: SnackbarHostState,
    onEvent: (LibraryEvent) -> Unit,
) {
    val text = stringResource(R.string.library_deleted)
    val undo = stringResource(R.string.library_undo)
    LaunchedEffect(deleted) {
        if (deleted == null) return@LaunchedEffect
        val answer = snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Long)
        val event =
            if (answer ==
                SnackbarResult.ActionPerformed
            ) {
                LibraryEvent.UndoDelete
            } else {
                LibraryEvent.DeleteSettled
            }
        onEvent(event)
    }
}

@Composable
private fun Empty(onScan: () -> Unit) {
    LinkyMessage(
        stringResource(R.string.library_empty_title),
        stringResource(R.string.library_empty_hint),
        Modifier.padding(Spacing.l),
    ) {
        PixelButton(onClick = onScan, style = PixelButtonStyle.Filled) { Text(stringResource(R.string.library_scan)) }
    }
}

@Composable
private fun OpenedItem(
    open: OpenItem,
    navigation: ResultNavigation,
    pictures: PictureActions,
    snackbar: SnackbarHostState,
    onEvent: (LibraryEvent) -> Unit,
    organise: @Composable () -> Unit,
) {
    val close = { onEvent(LibraryEvent.SheetClosed) }
    val leaving = navigation.leavingAfter(close)
    val longUrl = open.item.longUrl
    val destination = open.reading.inspection?.takeIf { it.url != null }
    val whenMade = stringResource(R.string.library_made_at, dateOf(open.item), timeOf(open.item))
    when {
        open.made != null ->
            MadeCodeSheet(
                open.made,
                open.item.look ?: QrLook.CLASSIC,
                open.reading.inspection,
                pictures,
                snackbar,
                close,
            ) {
                organise()
                Footer(open.item, whenMade, onEvent)
            }
        longUrl != null && destination != null ->
            ShortLinkSheet(open.item.content, longUrl, destination, leaving, close) {
                organise()
                Text(
                    stringResource(R.string.library_short_link_stays),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Footer(open.item, whenMade, onEvent)
            }
        else ->
            ResultSheet(open.item.content, open.reading.payload, open.reading.inspection, leaving, close) {
                val whenScanned = stringResource(R.string.library_scanned_at, dateOf(open.item), timeOf(open.item))
                organise()
                Footer(open.item, listOfNotNull(whenScanned, times(open.item)).joinToString(" \u00B7 "), onEvent)
            }
    }
}

@Composable
private fun Footer(
    item: SavedItem,
    text: String,
    onEvent: (LibraryEvent) -> Unit,
) = ResultFooter(text) {
    TextButton(onClick = { onEvent(LibraryEvent.Delete(item.id)) }) { Text(stringResource(R.string.library_delete)) }
}

@Composable
private fun dateOf(item: SavedItem): String {
    val context = LocalContext.current
    return remember(item.updatedAt) { DateFormat.getMediumDateFormat(context).format(Date(item.updatedAt)) }
}
