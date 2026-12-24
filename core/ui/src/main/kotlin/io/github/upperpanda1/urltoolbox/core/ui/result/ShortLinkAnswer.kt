package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.CodeIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.OpenAction
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.url.webHostOf

/**
 * A short link the person made, new or from the Library (ui-build-plan.md §6.4, §6.7): both ends on a card, then Copy,
 * Share and Open. The app knows where its own link goes, so it says so instead of "Can't tell yet", and warns when
 * the destination calls for it.
 *
 * @param longUrl where it goes, exactly as the service got it, with every part that was put back.
 * @param destination the offline check of [longUrl].
 * @param makeCode takes the short link to the QR codes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortLinkAnswer(
    shortUrl: String,
    longUrl: String,
    destination: UrlInspection,
    actions: LinkActions,
    makeCode: (String) -> Unit,
    @StringRes heading: Int = R.string.short_link,
) {
    val target = present(destination)
    PayloadCard(
        KindLook(CodeIcons.Link, heading),
        listOf(
            PayloadRow(R.string.short_link, RowValue.Link(shortUrl, webHostOf(shortUrl))),
            PayloadRow(R.string.short_link_goes_to, RowValue.Link(longUrl, target.cardDomain)),
        ),
        Modifier.testTag("short_link_card"),
    )
    Column {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PixelButton(onClick = { actions.copy(shortUrl) }, style = PixelButtonStyle.Filled) {
                Text(stringResource(R.string.link_copy))
            }
            PixelButton(onClick = { actions.share(shortUrl) }) { Text(stringResource(R.string.link_share)) }
            PixelButton(onClick = { actions.open(shortUrl) }) {
                val open = if (target.open == OpenAction.Open) R.string.link_open else R.string.link_open_anyway
                Text(stringResource(open))
            }
        }
        QuietAction(stringResource(R.string.link_make_code)) { makeCode(shortUrl) }
    }
    if (target.verdict >= Verdict.CAUTION) Reasons(target.reasons)
}
