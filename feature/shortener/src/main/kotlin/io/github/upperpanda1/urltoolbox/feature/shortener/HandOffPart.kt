package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkInput
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction

/**
 * A service without an interface for apps: the link goes to the clipboard, the person shortens it on the website and
 * brings the short link back (ui-build-plan.md §10.5). The app itself contacts nobody.
 *
 * @param careful the link has a warning, so the button is drawn like "Shorten anyway".
 */
@Composable
internal fun HandOffPart(
    step: ShortenStep,
    service: ShortenerId,
    link: String,
    careful: Boolean,
    actions: LinkActions,
    onEvent: (ShortenEvent) -> Unit,
) {
    val copyAndOpen = {
        actions.copy(link)
        actions.open("https://${service.host}/")
        onEvent(ShortenEvent.HandedOff(link))
    }
    if (step !is ShortenStep.HandedOff) {
        PixelButton(
            onClick = copyAndOpen,
            modifier = Modifier.testTag("shorten_hand_off"),
            style = if (careful) PixelButtonStyle.Outlined else PixelButtonStyle.Filled,
        ) { Text(stringResource(R.string.shorten_hand_off, service.host)) }
        return
    }
    NoteRow(
        stringResource(R.string.shorten_handed_off),
        stringResource(R.string.shorten_handed_off_text, service.host),
    )
    LinkInput(
        step.text,
        folded = null,
        stringResource(R.string.shorten_returned_label),
        stringResource(R.string.shorten_returned_placeholder),
        onChange = { onEvent(ShortenEvent.ShortLinkChanged(it)) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        when (step.returned) {
            Returned.Nothing -> Unit
            Returned.NoLink -> Note(stringResource(R.string.shorten_no_link))
            Returned.LongLink -> Note(stringResource(R.string.shorten_returned_long))
            is Returned.ShortLink ->
                PixelButton(onClick = { onEvent(ShortenEvent.KeepShortLink) }, style = PixelButtonStyle.Filled) {
                    Text(stringResource(R.string.shorten_returned_save))
                }
        }
        QuietAction(stringResource(R.string.shorten_open_again, service.host), onClick = copyAndOpen)
    }
}
