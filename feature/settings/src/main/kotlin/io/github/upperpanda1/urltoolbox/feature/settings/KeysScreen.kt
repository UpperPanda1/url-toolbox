package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.SecretField
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions

/** @param onOpenLink opens a link in a real browser; false when there is none. */
@Composable
fun KeysRoute(
    onBack: () -> Unit,
    onOpenLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: KeysViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    KeysScreen(state, viewModel::onEvent, onBack, onOpenLink, modifier)
}

/** The person's own keys, one card per service (ui-build-plan.md §10.4). */
@Composable
fun KeysScreen(
    state: KeysUiState?,
    onEvent: (KeysEvent) -> Unit,
    onBack: () -> Unit,
    onOpenLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val links = rememberLinkActions(onOpenLink, snackbar)
    SettingsPage(stringResource(R.string.settings_keys), "screen_Keys", onBack, modifier, snackbar) {
        Hint(stringResource(R.string.keys_privacy))
        state?.keys?.forEach { (owner, key) -> KeyCard(owner, key, links.open, onEvent) }
    }
    when (val dialog = state?.dialog) {
        is KeysDialog.Add -> AddDialog(dialog, onEvent)
        is KeysDialog.Remove -> RemoveDialog(dialog, onEvent)
        null -> Unit
    }
}

@Composable
private fun KeyCard(
    owner: KeyOwner,
    key: KeyState,
    openLink: (String) -> Unit,
    onEvent: (KeysEvent) -> Unit,
) {
    val look = owner.look()
    SettingsCard(look.host) {
        Column(
            Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            when (key) {
                KeyState.None -> Hint(stringResource(look.about))
                KeyState.Saved ->
                    Hint(
                        stringResource(R.string.keys_saved),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                KeyState.Unreadable ->
                    NoteRow(stringResource(R.string.keys_unreadable), stringResource(R.string.keys_unreadable_text))
            }
            KeyActions(owner, key, openLink, onEvent)
        }
    }
}

/** Every card has the same words, so TalkBack also says whose key each is about. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyActions(
    owner: KeyOwner,
    key: KeyState,
    openLink: (String) -> Unit,
    onEvent: (KeysEvent) -> Unit,
) {
    val look = owner.look()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (key == KeyState.Saved) {
            Word(R.string.keys_replace, R.string.keys_replace_for, look.host) { onEvent(KeysEvent.AddTapped(owner)) }
        } else {
            val spoken = stringResource(R.string.keys_add_for, look.host)
            PixelButton(
                onClick = { onEvent(KeysEvent.AddTapped(owner)) },
                modifier = Modifier.semantics { contentDescription = spoken },
            ) { Text(stringResource(R.string.keys_add)) }
        }
        if (key == KeyState.None) {
            Word(R.string.keys_get, R.string.keys_get_from, look.host) { openLink(look.page) }
        } else {
            Word(R.string.keys_remove, R.string.keys_remove_for, look.host) { onEvent(KeysEvent.RemoveTapped(owner)) }
        }
    }
}

@Composable
private fun Word(
    @StringRes text: Int,
    @StringRes spoken: Int,
    host: String,
    onClick: () -> Unit,
) = QuietAction(stringResource(text), stringResource(spoken, host), onClick)

/** The view model alone keeps what is typed: it survives turning the phone, and is written nowhere before Save. */
@Composable
private fun AddDialog(
    dialog: KeysDialog.Add,
    onEvent: (KeysEvent) -> Unit,
) {
    val look = dialog.owner.look()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppDialog(
        stringResource(R.string.keys_dialog_title, look.host),
        stringResource(R.string.keys_save),
        onAct = { onEvent(KeysEvent.Confirmed) },
        onDismiss = { onEvent(KeysEvent.Dismissed) },
        canAct = dialog.key != null,
        secret = true,
    ) {
        SecretField(
            dialog.typed,
            onChange = { onEvent(KeysEvent.Typed(it)) },
            stringResource(R.string.keys_field),
            Modifier.focusRequester(focus).testTag("key_field"),
            isError = dialog.isWrong || dialog.failed,
            onDone = { if (dialog.key != null) onEvent(KeysEvent.Confirmed) },
        ) {
            val text =
                when {
                    dialog.failed -> R.string.keys_save_failed
                    dialog.isWrong -> R.string.keys_not_a_key
                    else -> look.where
                }
            Text(stringResource(text), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

/** Asks first, as Clear history does, because a key can't be brought back. */
@Composable
private fun RemoveDialog(
    dialog: KeysDialog.Remove,
    onEvent: (KeysEvent) -> Unit,
) {
    val host = dialog.owner.look().host
    AppDialog(
        stringResource(R.string.keys_remove_title, host),
        stringResource(R.string.keys_remove),
        onAct = { onEvent(KeysEvent.Confirmed) },
        onDismiss = { onEvent(KeysEvent.Dismissed) },
    ) {
        Text(
            if (dialog.failed) {
                stringResource(R.string.keys_remove_failed)
            } else {
                stringResource(R.string.keys_remove_text, host)
            },
        )
    }
}

/** @property page where the service hands out keys, or says how. */
private class KeyLook(
    val host: String,
    @param:StringRes val about: Int,
    @param:StringRes val where: Int,
    val page: String,
)

private fun KeyOwner.look(): KeyLook =
    when (this) {
        KeyOwner.T_LY -> KeyLook("t.ly", R.string.keys_t_ly, R.string.keys_where_t_ly, "https://t.ly/docs")
        KeyOwner.TINYURL ->
            KeyLook(
                "tinyurl.com",
                R.string.keys_tinyurl,
                R.string.keys_where_tinyurl,
                "https://tinyurl.com/app/settings/api",
            )
        KeyOwner.SPOO_ME ->
            KeyLook("spoo.me", R.string.keys_spoo_me, R.string.keys_where_spoo_me, "https://spoo.me/dashboard")
        KeyOwner.VIRUSTOTAL ->
            KeyLook(
                "virustotal.com",
                R.string.keys_virustotal,
                R.string.keys_where_virustotal,
                "https://www.virustotal.com/gui/my-apikey",
            )
    }
