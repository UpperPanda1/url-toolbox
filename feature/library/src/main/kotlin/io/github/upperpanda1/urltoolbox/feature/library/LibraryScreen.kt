package io.github.upperpanda1.urltoolbox.feature.library

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultSheet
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
    LibraryScreen(state, viewModel::onEvent, onOpenSettings, onScan, navigation, modifier)
}

/** Everything saved, by day (ui-build-plan.md §5.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onScan: () -> Unit,
    navigation: ResultNavigation,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    OfferUndo(state.deleted, snackbar, onEvent)
    Scaffold(
        modifier = modifier.testTag("screen_Library"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.library_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(PixelIcons.Settings, contentDescription = stringResource(R.string.library_settings))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val days = state.days
            when {
                days == null -> Unit
                days.isEmpty() -> Empty(onScan)
                else -> Days(days, onEvent, Modifier.widthIn(max = MAX_WIDTH))
            }
        }
    }
    state.open?.let { OpenedItem(it, navigation, onEvent) }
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
    onEvent: (LibraryEvent) -> Unit,
) {
    val context = LocalContext.current
    val date = remember(open) { DateFormat.getMediumDateFormat(context).format(Date(open.item.updatedAt)) }
    val whenScanned = stringResource(R.string.library_scanned_at, date, timeOf(open.item))
    ResultSheet(
        payload = open.reading.payload,
        inspection = open.reading.inspection,
        navigation =
            ResultNavigation(navigation.openLink) {
                // Closed first, or the sheet would be open again on the way back.
                onEvent(LibraryEvent.SheetClosed)
                navigation.check(it)
            },
        onDismiss = { onEvent(LibraryEvent.SheetClosed) },
    ) {
        ResultFooter(listOfNotNull(whenScanned, times(open.item)).joinToString(" \u00B7 ")) {
            TextButton(onClick = { onEvent(LibraryEvent.Delete(open.item.id)) }) {
                Text(stringResource(R.string.library_delete))
            }
        }
    }
}

private val MAX_WIDTH = 640.dp
