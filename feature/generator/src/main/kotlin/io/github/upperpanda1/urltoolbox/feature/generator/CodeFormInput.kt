package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.ui.FoldedInput
import io.github.upperpanda1.urltoolbox.core.ui.SwitchRow
import io.github.upperpanda1.urltoolbox.core.ui.result.SmallAction
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/**
 * The form of one [kind], in the place of the field for a link (ui-build-plan.md §8.3). As there, it is one line with
 * Edit once there is a code and nobody is typing. Put it in a `key` of its kind: a form opened again starts folded and
 * with its password hidden.
 *
 * @param folded what the one line shows, or null to keep the form open.
 */
@Composable
internal fun CodeFormInput(
    kind: CodeKind,
    forms: CodeForms,
    folded: String?,
    onEvent: (MakeCodeEvent) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    // Not kept when the phone is turned: the form stays open then, but whoever was typing a password must not go on
    // in the first field, where it can be read.
    var tappedEdit by remember { mutableStateOf(false) }
    if (folded != null && !editing) {
        FoldedInput(
            folded,
            onEdit = {
                editing = true
                tappedEdit = true
            },
        )
    } else {
        Fields(kind, forms, takeFocus = tappedEdit, onEditing = { editing = it }, onEvent)
    }
}

/** @param takeFocus true when the reader tapped the folded line to change it, so the keyboard opens at once. */
@Composable
private fun Fields(
    kind: CodeKind,
    forms: CodeForms,
    takeFocus: Boolean,
    onEditing: (Boolean) -> Unit,
    onEvent: (MakeCodeEvent) -> Unit,
) {
    val fields = FormField.entries.filter { it.kind == kind }
    val first = remember { FocusRequester() }
    var typing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (takeFocus) first.requestFocus() }
    Column(
        Modifier.onFocusChanged {
            // Of the whole form: going from one field to the next isn't leaving it. As in LinkInput, the first call
            // comes before the request above.
            if (it.hasFocus != typing) onEditing(it.hasFocus)
            typing = it.hasFocus
        },
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        fields.forEach { field ->
            Field(
                field,
                forms[field],
                last = field == fields.last(),
                if (field == fields.first()) Modifier.focusRequester(first) else Modifier,
            ) { onEvent(MakeCodeEvent.FieldChanged(field, it)) }
        }
        if (kind == CodeKind.WIFI) {
            SwitchRow(
                stringResource(R.string.make_code_hidden_network),
                stringResource(R.string.make_code_hidden_network_hint),
                forms.hiddenNetwork,
                edge = Spacing.none,
            ) { onEvent(MakeCodeEvent.HiddenNetworkChanged(it)) }
        }
    }
}

@Composable
private fun Field(
    field: FormField,
    text: String,
    last: Boolean,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    val look = field.look()
    val secret = field == FormField.PASSWORD
    var shown by remember { mutableStateOf(!secret) }
    var typing by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier =
            modifier.fillMaxWidth().testTag("field_$field").onFocusChanged {
                if (typing && !it.isFocused) shown = !secret
                typing = it.isFocused
            },
        label = { Text(stringResource(look.label)) },
        textStyle = if (look.exact) UrlTextStyle else LocalTextStyle.current,
        singleLine = !field.lines,
        maxLines = if (field.lines) MAX_LINES else 1,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = if (secret) ({ ShowOrHide(shown) { shown = !shown } }) else null,
        supportingText = if (secret) ({ PasswordHint(text) }) else null,
        keyboardOptions =
            KeyboardOptions(
                look.capitals,
                autoCorrectEnabled = look.capitals == KeyboardCapitalization.Sentences,
                look.keyboard,
                imeAction =
                    when {
                        field.lines -> ImeAction.Default
                        last -> ImeAction.Done
                        else -> ImeAction.Next
                    },
            ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
    )
}

/** The word that results use beside a password. */
@Composable
private fun ShowOrHide(
    shown: Boolean,
    onClick: () -> Unit,
) = SmallAction(
    stringResource(if (shown) UiR.string.fold_hide else UiR.string.fold_show),
    stringResource(
        if (shown) UiR.string.fold_hide_section else UiR.string.fold_show_section,
        stringResource(UiR.string.result_password),
    ),
    onClick,
)

/** A hint, not a barrier: WPA3 and old networks take shorter ones. */
@Composable
private fun PasswordHint(password: String) =
    Text(
        stringResource(
            if (password.length in 1 until WPA2_LEAST) {
                R.string.make_code_password_short
            } else {
                R.string.make_code_password_hint
            },
        ),
    )

/**
 * How a field looks and which keyboard it opens.
 *
 * @property exact every letter counts, so it is set in the font of links, as on results.
 */
private class FieldLook(
    @param:StringRes val label: Int,
    val exact: Boolean = false,
    val keyboard: KeyboardType = KeyboardType.Text,
    val capitals: KeyboardCapitalization = KeyboardCapitalization.None,
)

private fun FormField.look(): FieldLook =
    when (this) {
        FormField.NETWORK -> FieldLook(UiR.string.result_network)
        FormField.PASSWORD -> FieldLook(UiR.string.result_password, exact = true, KeyboardType.Password)
        FormField.FIRST_NAME -> FieldLook(R.string.make_code_first_name, capitals = KeyboardCapitalization.Words)
        FormField.LAST_NAME -> FieldLook(R.string.make_code_last_name, capitals = KeyboardCapitalization.Words)
        FormField.PHONE, FormField.NUMBER -> FieldLook(UiR.string.result_phone, exact = true, KeyboardType.Phone)
        FormField.EMAIL -> FieldLook(UiR.string.result_email, exact = true, KeyboardType.Email)
        FormField.COMPANY -> FieldLook(UiR.string.result_company, capitals = KeyboardCapitalization.Words)
        FormField.WEBSITE -> FieldLook(UiR.string.result_website, exact = true, KeyboardType.Uri)
        FormField.MAIL_TO -> FieldLook(UiR.string.result_to, exact = true, KeyboardType.Email)
        FormField.SMS_TO -> FieldLook(UiR.string.result_to, exact = true, KeyboardType.Phone)
        FormField.SUBJECT -> FieldLook(UiR.string.result_subject, capitals = KeyboardCapitalization.Sentences)
        FormField.MAIL_BODY, FormField.SMS_BODY ->
            FieldLook(UiR.string.result_message, capitals = KeyboardCapitalization.Sentences)
    }

private const val MAX_LINES = 4

/** WPA2 passwords have 8 to 63 characters. */
private const val WPA2_LEAST = 8
