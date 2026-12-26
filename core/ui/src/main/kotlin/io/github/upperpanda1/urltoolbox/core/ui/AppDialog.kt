package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

/**
 * Material's dialog with content that scrolls. Nothing is changed before the button at the end; Cancel, Back or a tap
 * outside drops it.
 *
 * @param action what the button at the end says; it is gone while [canAct] is false.
 * @param secret keeps it out of screenshots, screen recordings and the picture among the recent apps.
 */
@Composable
fun AppDialog(
    title: String,
    action: String,
    onAct: () -> Unit,
    onDismiss: () -> Unit,
    canAct: Boolean = true,
    secret: Boolean = false,
    content: @Composable () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Column(Modifier.testTag("dialog_content").verticalScroll(rememberScrollState())) { content() } },
    confirmButton = { if (canAct) TextButton(onAct) { Text(action) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.dialog_cancel)) } },
    properties =
        DialogProperties(securePolicy = if (secret) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit),
)
