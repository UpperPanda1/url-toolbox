package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.EndingRule
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow

/** Which service gets the link: folded to the chosen one, since most people choose once. */
@Composable
internal fun ServiceCard(
    chosen: ShortenerId,
    keys: Set<KeyOwner>,
    onChoose: (ShortenerId) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val about = stringResource(chosen.about(chosen.keyOwner in keys))
    FoldCard(
        stringResource(R.string.shorten_service),
        expanded,
        onToggle = { expanded = !expanded },
        summary =
            buildAnnotatedString {
                withStyle(UrlTextStyle.toSpanStyle()) { append(chosen.host) }
                append("\n")
                append(about)
            }.takeUnless { expanded },
    ) {
        Column(Modifier.selectableGroup()) {
            ShortenerId.entries.forEach { service ->
                RadioRow(
                    service.host,
                    selected = service == chosen,
                    hint = stringResource(service.about(service.keyOwner in keys)),
                    exact = true,
                    edge = Spacing.none,
                ) { onChoose(service) }
            }
        }
    }
}

@StringRes
private fun ShortenerId.about(withKey: Boolean): Int =
    when (this) {
        ShortenerId.SPOO_ME -> if (withKey) R.string.shorten_spoo_me_key else R.string.shorten_spoo_me
        ShortenerId.IS_GD -> R.string.shorten_is_gd
        ShortenerId.V_GD -> R.string.shorten_v_gd
        ShortenerId.TINYURL -> if (withKey) R.string.shorten_tinyurl_key else R.string.shorten_tinyurl
        ShortenerId.T_LY -> if (withKey) R.string.shorten_with_key else R.string.shorten_needs_key
        ShortenerId.SMARTLNKS -> R.string.shorten_on_website
    }

/** An ending of the reader's own, for the services that take one. */
@Composable
internal fun EndingCard(
    service: ShortenerId,
    rule: EndingRule,
    ending: String,
    onChange: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val random = stringResource(R.string.shorten_ending_random)
    FoldCard(
        stringResource(R.string.shorten_ending),
        expanded,
        onToggle = { expanded = !expanded },
        summary = AnnotatedString(ending.ifEmpty { random }).takeUnless { expanded },
    ) {
        OutlinedTextField(
            value = ending,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().padding(end = Spacing.s).testTag("shorten_ending"),
            label = {
                // The address in front isn't read with the field, and is hidden while the field is empty.
                val spoken = stringResource(R.string.shorten_ending_spoken, service.host)
                Text(
                    stringResource(R.string.shorten_ending_label),
                    Modifier.semantics { contentDescription = spoken },
                )
            },
            prefix = { Text("${service.host}/", style = UrlTextStyle) },
            supportingText = { Text(rule.asText()) },
            isError = ending.isNotEmpty() && !rule.accepts(ending),
            textStyle = UrlTextStyle,
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
    }
}

/** "5 to 30 letters, digits or _" */
@Composable
internal fun EndingRule.asText(): String =
    pluralStringResource(
        if (hyphen) R.plurals.shorten_ending_rule_hyphen else R.plurals.shorten_ending_rule,
        length.last,
        length.first,
        length.last,
    )
