package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.R

/**
 * What a card's content can be used for.
 *
 * @param sayText whether a link with the same two buttons follows, so that a screen reader says which these are.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PayloadButtons(
    view: PayloadView,
    main: PayloadAction?,
    actions: ResultActions,
    sayText: Boolean,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        main?.let {
            val doubtful = it is PayloadAction.Dial && it.anyway
            val style = if (doubtful) PixelButtonStyle.Outlined else PixelButtonStyle.Filled
            PixelButton(onClick = { actions.launch(it) }, style = style) {
                Text(stringResource(it.label()))
            }
        }
        val copy = view.copy
        PixelButton(
            onClick = { if (copy.secret) actions.link.copySecret(copy.text) else actions.link.copy(copy.text) },
            modifier = Modifier.spokenAs(R.string.result_copy_text_spoken.takeIf { sayText }),
        ) {
            Text(stringResource(copy.label))
        }
        view.share?.let { text ->
            PixelButton(
                onClick = { actions.link.share(text) },
                modifier = Modifier.spokenAs(R.string.result_share_text_spoken.takeIf { sayText }),
            ) { Text(stringResource(R.string.link_share)) }
        }
    }
}

@Composable
private fun Modifier.spokenAs(
    @StringRes name: Int?,
): Modifier {
    val words = stringResource(name ?: return this)
    return semantics { contentDescription = words }
}

@StringRes
private fun PayloadAction.label(): Int =
    when (this) {
        is PayloadAction.Connect -> R.string.result_connect
        PayloadAction.WifiSettings -> R.string.result_wifi_settings
        is PayloadAction.AddContact -> R.string.result_add_contact
        is PayloadAction.WriteEmail -> R.string.result_write_email
        is PayloadAction.Dial -> if (anyway) R.string.result_dial_anyway else R.string.result_dial
        is PayloadAction.OpenAuthenticator -> R.string.result_open_authenticator
        PayloadAction.EsimSettings -> R.string.result_esim_settings
        is PayloadAction.OpenPayment -> R.string.result_open_payment
        is PayloadAction.WriteMessage -> R.string.result_write_message
        is PayloadAction.OpenMap -> R.string.result_open_map
        is PayloadAction.AddEvent -> R.string.result_add_event
        is PayloadAction.SearchWeb -> R.string.result_search_web
    }
