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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.art.Linky
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.pixelOutline
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.verdictColors
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/**
 * The answer for a link (ui-build-plan.md §4.12): Linky and the verdict word (or [word], such as "Not a web link")
 * on the verdict's fill, the link, and an optional [message] with one line of context. Only the word is a live
 * region, so the reader hears a new verdict once, not every change of the link.
 *
 * @param url the link to show, with whatever cleaning took out still in it.
 * @param cleaned the link that Open, Copy and Share use; what [url] has beyond it is crossed out.
 */
@Composable
fun VerdictCard(
    verdict: Verdict,
    url: String,
    registrableDomain: String?,
    modifier: Modifier = Modifier,
    cleaned: String? = null,
    word: String? = null,
    message: String? = null,
) {
    val look = verdict.look()
    val paint = look.tone.paint()
    val shape = SteppedCornerShape()
    Column(
        modifier
            .fillMaxWidth()
            .background(paint.fill, shape)
            .border(OUTLINE_WIDTH, paint.outline, shape)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Linky(look.pose)
            Text(
                word ?: stringResource(look.word),
                style = MaterialTheme.typography.headlineSmall,
                color = paint.ink,
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        UrlText(url, registrableDomain, color = paint.ink, cleaned = cleaned)
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = paint.ink) }
    }
}

private class TonePaint(
    val fill: Color,
    val ink: Color,
    val outline: Color,
)

/** The three verdict colours are fixed; "can't tell yet" is no verdict, so it takes the surface's colours. */
@Composable
private fun VerdictTone.paint(): TonePaint {
    val colors = MaterialTheme.verdictColors
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        VerdictTone.Safe -> TonePaint(colors.safe, colors.onVerdict, colors.outline)
        VerdictTone.Neutral -> TonePaint(scheme.surfaceContainerHigh, scheme.onSurface, MaterialTheme.pixelOutline)
        VerdictTone.Caution -> TonePaint(colors.caution, colors.onVerdict, colors.outline)
        VerdictTone.Danger -> TonePaint(colors.danger, colors.onVerdict, colors.outline)
    }
}

private val OUTLINE_WIDTH = 2.dp
