package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import io.github.upperpanda1.urltoolbox.feature.library.R

/**
 * Names a folder or a tag.
 *
 * @param name what it is called now; empty for a new one.
 * @param others the names next to it, which it can't have, and [taken] says so.
 */
@Composable
internal fun NameDialog(
    title: String,
    name: String,
    others: List<String>,
    taken: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(name, TextRange(name.length)))
    }
    val check = checkName(typed.text, others)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppDialog(
        title,
        stringResource(R.string.organise_save),
        onAct = { onSave(typed.text) },
        onDismiss,
        canAct = check == NameCheck.Fine,
    ) {
        OutlinedTextField(
            typed,
            onValueChange = { typed = if (it.text.length > MAX_TYPED) it.copy(text = it.text.take(MAX_TYPED)) else it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(stringResource(R.string.organise_name)) },
            supportingText = { if (check == NameCheck.Taken) Text(taken) },
            isError = check == NameCheck.Taken,
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (check == NameCheck.Fine) onSave(typed.text) }),
        )
    }
}
