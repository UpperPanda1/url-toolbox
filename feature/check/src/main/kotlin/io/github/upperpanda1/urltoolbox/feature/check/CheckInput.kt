package io.github.upperpanda1.urltoolbox.feature.check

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle

/**
 * Where the link goes in. Once there is a result ([foldable]) and the reader isn't typing, it folds to one line,
 * so the link isn't shown twice in full above and on the card.
 */
@Composable
internal fun CheckInput(
    input: String,
    foldable: Boolean,
    onEvent: (CheckEvent) -> Unit,
    onPaste: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (foldable && !editing) {
        FoldedInput(input, onEdit = { editing = true })
    } else {
        InputRow(input, takeFocus = editing, onEditing = { editing = it }, onEvent, onPaste)
    }
}

@Composable
private fun FoldedInput(
    input: String,
    onEdit: () -> Unit,
) {
    val shape = SteppedCornerShape(steps = 1)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.check_edit), onClick = onEdit)
            .heightIn(min = TOUCH_TARGET)
            .padding(horizontal = Spacing.l, vertical = Spacing.s)
            .testTag("check_input_folded"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            input,
            style = UrlTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.check_edit), style = MaterialTheme.typography.labelLarge)
    }
}

/** @param takeFocus true when the reader tapped the folded line to change it, so the keyboard opens at once. */
@Composable
private fun InputRow(
    input: String,
    takeFocus: Boolean,
    onEditing: (Boolean) -> Unit,
    onEvent: (CheckEvent) -> Unit,
    onPaste: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (takeFocus) requester.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = input,
            onValueChange = { onEvent(CheckEvent.InputChanged(it)) },
            modifier =
                Modifier
                    .weight(1f)
                    .testTag("check_input")
                    .focusRequester(requester)
                    .onFocusChanged {
                        // The first call reports "not focused" before the request above runs; that isn't leaving.
                        if (it.isFocused != focused) onEditing(it.isFocused)
                        focused = it.isFocused
                    },
            label = { Text(stringResource(R.string.check_field_label)) },
            placeholder = { Text(stringResource(R.string.check_field_placeholder)) },
            textStyle = UrlTextStyle,
            maxLines = MAX_INPUT_LINES,
            trailingIcon = {
                if (input.isNotEmpty()) {
                    IconButton(onClick = { onEvent(CheckEvent.InputChanged("")) }) {
                        Icon(PixelIcons.Close, contentDescription = stringResource(R.string.check_clear))
                    }
                }
            },
            keyboardOptions =
                KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        PixelButton(
            onClick = {
                focus.clearFocus()
                onPaste()
            },
            style = if (input.isBlank()) PixelButtonStyle.Filled else PixelButtonStyle.Tonal,
        ) { Text(stringResource(R.string.check_paste)) }
    }
}

private const val MAX_INPUT_LINES = 4
