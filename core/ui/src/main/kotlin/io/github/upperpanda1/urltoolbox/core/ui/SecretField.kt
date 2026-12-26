package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.ui.result.SmallAction

/**
 * A field for a password or a key: dots, until Show is tapped, and dots again once it is left. Every letter counts, so
 * it is set in the font of links, and the keyboard neither corrects nor learns it.
 *
 * @param label what it is, also in "Show Password" for TalkBack.
 */
@Composable
fun SecretField(
    text: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    supportingText: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier =
            modifier.fillMaxWidth().onFocusChanged {
                if (typing && !it.isFocused) shown = false
                typing = it.isFocused
            },
        label = { Text(label) },
        textStyle = UrlTextStyle,
        singleLine = true,
        isError = isError,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            SmallAction(
                stringResource(if (shown) R.string.fold_hide else R.string.fold_show),
                stringResource(if (shown) R.string.fold_hide_section else R.string.fold_show_section, label),
                onClick = { shown = !shown },
            )
        },
        supportingText = supportingText,
        keyboardOptions =
            KeyboardOptions(
                KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                KeyboardType.Password,
                imeAction,
            ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
}
