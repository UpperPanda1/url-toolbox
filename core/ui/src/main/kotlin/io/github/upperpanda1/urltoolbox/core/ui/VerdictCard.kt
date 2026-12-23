package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.art.Linky
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.verdictColors
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/**
 * The answer for a link (ui-build-plan.md §4.3): Linky and the verdict word (or [word], such as "Not a
 * web link") on the verdict fill, the
 * link, an optional [message] (such as why a check is incomplete), and the final link under "Goes to"
 * when the link was unwrapped or traced. Only the word is a live region, so the reader hears a new
 * verdict once, not every change of the link.
 */
@Composable
fun VerdictCard(
    verdict: Verdict,
    url: String,
    registrableDomain: String?,
    modifier: Modifier = Modifier,
    word: String? = null,
    message: String? = null,
    goesTo: String? = null,
    goesToDomain: String? = null,
) {
    val look = verdict.look()
    val colors = MaterialTheme.verdictColors
    val fill =
        when (look.tone) {
            VerdictTone.Safe -> colors.safe
            VerdictTone.Neutral -> MaterialTheme.colorScheme.surfaceContainerHigh
            VerdictTone.Caution -> colors.caution
            VerdictTone.Danger -> colors.danger
        }
    val shape = SteppedCornerShape()
    Column(
        modifier
            .fillMaxWidth()
            .background(fill, shape)
            .border(OUTLINE_WIDTH, colors.outline, shape)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Linky(look.pose)
            Text(
                word ?: stringResource(look.word),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onVerdict,
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onVerdict) }
        UrlText(url, registrableDomain, color = colors.onVerdict)
        if (goesTo != null) {
            Text(
                stringResource(R.string.verdict_goes_to),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onVerdict,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            UrlText(goesTo, goesToDomain, color = colors.onVerdict)
        }
    }
}

private val OUTLINE_WIDTH = 2.dp
