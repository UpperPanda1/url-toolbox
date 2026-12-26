package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow
import io.github.upperpanda1.urltoolbox.core.ui.look
import io.github.upperpanda1.urltoolbox.feature.library.R

/** A name, a colour, or both. The keyboard waits for a tap, because a colour alone is fine. */
@Composable
internal fun LabelDialog(
    title: String,
    color: LabelColor?,
    onDone: (String, LabelColor?) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf(title) }
    var chosen by rememberSaveable { mutableStateOf(color) }
    val focus = LocalFocusManager.current
    AppDialog(
        stringResource(R.string.organise_label),
        stringResource(R.string.organise_done),
        onAct = { onDone(typed, chosen) },
        onDismiss,
    ) {
        OutlinedTextField(
            typed,
            onValueChange = { typed = it.take(MAX_TYPED) },
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.s),
            label = { Text(stringResource(R.string.organise_name)) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        Column(Modifier.selectableGroup()) {
            RadioRow(stringResource(R.string.organise_no_colour), chosen == null, edge = Spacing.none) { chosen = null }
            LabelColor.entries.forEach { option ->
                val look = option.look()
                RadioRow(
                    stringResource(look.name),
                    selected = option == chosen,
                    edge = Spacing.none,
                    swatch = look.color,
                ) { chosen = option }
            }
        }
    }
}
