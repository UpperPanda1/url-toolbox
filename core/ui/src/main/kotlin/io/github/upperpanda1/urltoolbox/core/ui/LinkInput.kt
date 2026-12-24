package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import kotlinx.coroutines.launch

/**
 * Where a link goes in. Once there is something to fold to ([folded]) and the reader isn't typing, it is one line
 * with Edit, so the link isn't shown twice in full.
 *
 * @param folded what the one-line form shows, or null to keep the field open.
 * @param lines the field takes any text, not only a link: Enter makes a new line.
 */
@Composable
fun LinkInput(
    input: String,
    folded: String?,
    label: String,
    placeholder: String,
    lines: Boolean = false,
    onChange: (String) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (folded != null && !editing) {
        FoldedInput(folded, onEdit = { editing = true })
    } else {
        InputRow(input, label, placeholder, lines, takeFocus = editing, onEditing = { editing = it }, onChange)
    }
}

@Composable
private fun FoldedInput(
    text: String,
    onEdit: () -> Unit,
) {
    val shape = SteppedCornerShape(steps = 1)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.input_edit), onClick = onEdit)
            .heightIn(min = ScreenSize.touchTarget)
            .padding(horizontal = Spacing.l, vertical = Spacing.s)
            .testTag("link_input_folded"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text,
            style = UrlTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.input_edit), style = MaterialTheme.typography.labelLarge)
    }
}

/** @param takeFocus true when the reader tapped the folded line to change it, so the keyboard opens at once. */
@Composable
private fun InputRow(
    input: String,
    label: String,
    placeholder: String,
    lines: Boolean,
    takeFocus: Boolean,
    onEditing: (Boolean) -> Unit,
    onChange: (String) -> Unit,
) {
    val paste = rememberPaste(onChange)
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (takeFocus) requester.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = input,
            onValueChange = onChange,
            modifier =
                Modifier
                    .weight(1f)
                    .testTag("link_input")
                    .focusRequester(requester)
                    .onFocusChanged {
                        // The first call reports "not focused" before the request above runs; that isn't leaving.
                        if (it.isFocused != focused) onEditing(it.isFocused)
                        focused = it.isFocused
                    },
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            textStyle = UrlTextStyle,
            maxLines = MAX_INPUT_LINES,
            trailingIcon = {
                if (input.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }) {
                        Icon(PixelIcons.Close, contentDescription = stringResource(R.string.input_clear))
                    }
                }
            },
            keyboardOptions =
                KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = if (lines) KeyboardType.Text else KeyboardType.Uri,
                    imeAction = if (lines) ImeAction.Default else ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        PixelButton(
            onClick = {
                focus.clearFocus()
                paste()
            },
            style = if (input.isBlank()) PixelButtonStyle.Filled else PixelButtonStyle.Tonal,
        ) { Text(stringResource(R.string.input_paste)) }
    }
}

/** Puts the clipboard's text in the field, when the reader asks for it. */
@Composable
private fun rememberPaste(onText: (String) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    return {
        scope.launch {
            val clip = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }
            val text = clip?.getItemAt(0)?.coerceToText(context)
            if (!text.isNullOrBlank()) onText(text.toString())
        }
    }
}

private const val MAX_INPUT_LINES = 4
