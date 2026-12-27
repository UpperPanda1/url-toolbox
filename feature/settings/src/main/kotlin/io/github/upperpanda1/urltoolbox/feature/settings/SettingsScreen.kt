package io.github.upperpanda1.urltoolbox.feature.settings

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow
import io.github.upperpanda1.urltoolbox.core.ui.SwitchRow
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions

/** Where the source is and questions are asked, in the open. The app itself sends nothing there. */
private const val PROJECT_PAGE = "https://github.com/UpperPanda1/url-toolbox"

/**
 * Settings, wired to its ViewModel.
 *
 * @param onOpenLink opens a link in a real browser; false when there is none.
 */
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenKeys: () -> Unit,
    onOpenLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    transfer: TransferViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val library by transfer.uiState.collectAsStateWithLifecycle()
    val windows = rememberFileWindows(transfer::onEvent)
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    SettingsScreen(
        state,
        remember {
            context.versionName()
        },
        viewModel::onEvent,
        onBack,
        onOpenLicences,
        onOpenKeys,
        onOpenLink,
        modifier,
        snackbar,
    ) { LibraryCard(library, transfer::onEvent, windows, snackbar) }
}

/**
 * The first Settings screen (ui-build-plan.md §5.6). Later features add their own cards.
 *
 * @param library the card of that name, which has a view model of its own.
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState?,
    version: String,
    onEvent: (SettingsEvent) -> Unit,
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenKeys: () -> Unit,
    onOpenLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    library: @Composable () -> Unit,
) = SettingsPage(stringResource(R.string.settings_title), "screen_Settings", onBack, modifier, snackbar) {
    if (state != null) {
        Scans(state, onEvent)
        library()
        // Older Android versions have no wallpaper colours to take.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsCard(stringResource(R.string.settings_look)) {
                SwitchRow(
                    stringResource(R.string.settings_dynamic_color),
                    stringResource(R.string.settings_dynamic_color_hint),
                    state.dynamicColor,
                ) { onEvent(SettingsEvent.DynamicColor(it)) }
            }
        }
    }
    SettingsCard(stringResource(R.string.settings_services)) {
        TextRow(
            stringResource(R.string.settings_keys),
            stringResource(R.string.settings_keys_hint),
            onClick = onOpenKeys,
        )
    }
    SettingsCard(stringResource(R.string.settings_about)) {
        TextRow(stringResource(R.string.settings_version), version)
        val links = rememberLinkActions(onOpenLink, snackbar)
        TextRow(
            stringResource(R.string.settings_questions),
            stringResource(R.string.settings_questions_hint),
            onClick = { links.open(PROJECT_PAGE) },
        )
        TextRow(
            stringResource(R.string.settings_licences),
            stringResource(R.string.settings_licences_hint),
            onClick = onOpenLicences,
        )
    }
}

@Composable
private fun Scans(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
) = SettingsCard(stringResource(R.string.settings_scans)) {
    SwitchRow(
        stringResource(R.string.settings_save_scans),
        stringResource(R.string.settings_save_scans_hint),
        state.saveScans,
    ) { onEvent(SettingsEvent.SaveScans(it)) }
    Column(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s)) {
        Text(stringResource(R.string.settings_keep), style = MaterialTheme.typography.bodyLarge)
        Hint(stringResource(R.string.settings_keep_hint))
    }
    Column(Modifier.selectableGroup()) {
        HistoryRetention.entries.forEach { value ->
            RadioRow(
                stringResource(value.label()),
                selected = value == state.retention,
            ) { onEvent(SettingsEvent.Retention(value)) }
        }
    }
    ClearHistory(state.clearable) { onEvent(SettingsEvent.ClearHistory) }
    if (state.clearFailed) {
        NoteRow(stringResource(R.string.settings_clear_failed), text = null, Modifier.padding(Spacing.m))
    }
}

@StringRes
private fun HistoryRetention.label(): Int =
    when (this) {
        HistoryRetention.FOREVER -> R.string.settings_keep_forever
        HistoryRetention.DAYS_90 -> R.string.settings_keep_90
        HistoryRetention.DAYS_30 -> R.string.settings_keep_30
    }

/** Asks first, because this one can't be undone (ui-ux.md §6). */
@Composable
private fun ClearHistory(
    count: Int,
    onClear: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s)) {
        if (count == 0) {
            Hint(stringResource(R.string.settings_nothing_to_clear))
        } else {
            PixelButton(onClick = { asking = true }) { Text(stringResource(R.string.settings_clear)) }
        }
    }
    if (asking && count > 0) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.settings_clear_title)) },
            text = { Text(pluralStringResource(R.plurals.settings_clear_text, count, count)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onClear()
                }) { Text(stringResource(R.string.settings_clear_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.settings_clear_cancel)) }
            },
        )
    }
}

@Composable
private fun TextRow(
    title: String,
    text: String,
    onClick: (() -> Unit)? = null,
) {
    val tap = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Column(Modifier.fillMaxWidth().then(tap).padding(horizontal = Spacing.m, vertical = Spacing.s)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Hint(text)
    }
}

@Composable
internal fun Hint(
    text: String,
    modifier: Modifier = Modifier,
) = Text(
    text,
    modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private fun Context.versionName(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
