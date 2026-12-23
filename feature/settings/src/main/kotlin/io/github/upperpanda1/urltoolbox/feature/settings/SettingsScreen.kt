package io.github.upperpanda1.urltoolbox.feature.settings

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention

/** Settings, wired to its ViewModel. */
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SettingsScreen(state, remember { context.versionName() }, viewModel::onEvent, onBack, onOpenLicences, modifier)
}

/** The first Settings screen (ui-build-plan.md §5.6). Later features add their own cards. */
@Composable
fun SettingsScreen(
    state: SettingsUiState?,
    version: String,
    onEvent: (SettingsEvent) -> Unit,
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    modifier: Modifier = Modifier,
) = SettingsPage(stringResource(R.string.settings_title), "screen_Settings", onBack, modifier) {
    if (state != null) {
        Scans(state, onEvent)
        // Older Android versions have no wallpaper colours to take.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsCard(stringResource(R.string.settings_look)) {
                SwitchRow(R.string.settings_dynamic_color, R.string.settings_dynamic_color_hint, state.dynamicColor) {
                    onEvent(SettingsEvent.DynamicColor(it))
                }
            }
        }
    }
    SettingsCard(stringResource(R.string.settings_about)) {
        TextRow(stringResource(R.string.settings_version), version)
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
    SwitchRow(R.string.settings_save_scans, R.string.settings_save_scans_hint, state.saveScans) {
        onEvent(SettingsEvent.SaveScans(it))
    }
    Column(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s)) {
        Text(stringResource(R.string.settings_keep), style = MaterialTheme.typography.bodyLarge)
        Hint(stringResource(R.string.settings_keep_hint))
    }
    Column(Modifier.selectableGroup()) {
        HistoryRetention.entries.forEach { value ->
            RadioRow(value.label(), selected = value == state.retention) { onEvent(SettingsEvent.Retention(value)) }
        }
    }
    ClearHistory(state.clearable) { onEvent(SettingsEvent.ClearHistory) }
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
            title = { Text(pluralStringResource(R.plurals.settings_clear_title, count, count)) },
            text = { Text(stringResource(R.string.settings_clear_text)) },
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
private fun SwitchRow(
    @StringRes title: Int,
    @StringRes hint: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Hint(stringResource(hint))
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun RadioRow(
    @StringRes title: Int,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = TOUCH_TARGET)
            .padding(horizontal = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        RadioButton(selected, onClick = null)
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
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
private fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun Context.versionName(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

private val TOUCH_TARGET = 48.dp
