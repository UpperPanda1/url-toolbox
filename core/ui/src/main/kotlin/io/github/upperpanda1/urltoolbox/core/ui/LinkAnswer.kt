package io.github.upperpanda1.urltoolbox.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.Severity

/**
 * The answer for one link, the same wherever a link is shown (ui-build-plan.md §4.12, §5.4): the verdict card,
 * then Open, Copy and Share. The caller adds [Reasons] and what else it has, with its own spacing.
 */
@Composable
fun LinkAnswer(
    view: LinkView,
    actions: LinkActions,
    modifier: Modifier = Modifier,
) {
    VerdictCard(
        verdict = view.verdict,
        url = view.cardUrl,
        registrableDomain = view.cardDomain,
        modifier = modifier,
        cleaned = view.actionLink,
        word = if (view.context == CardContext.NotWeb) stringResource(R.string.link_not_web_word) else null,
        message = view.context?.let { contextText(it, view.nonWeb?.scheme.orEmpty()) },
    )
    LinkButtons(view, actions)
}

@Composable
private fun contextText(
    context: CardContext,
    scheme: String,
): String =
    when (context) {
        CardContext.HidesDestination -> stringResource(R.string.link_hides_message)
        CardContext.MaySendOn -> stringResource(R.string.link_sends_on_message)
        CardContext.NotWeb -> stringResource(R.string.link_not_web_message, scheme)
        CardContext.Dangerous -> stringResource(R.string.link_dangerous_message)
        CardContext.Incomplete -> stringResource(R.string.link_incomplete_message)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkButtons(
    view: LinkView,
    actions: LinkActions,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        when (view.open) {
            OpenAction.Open ->
                PixelButton(onClick = { actions.open(view.actionLink) }, style = PixelButtonStyle.Filled) {
                    Text(stringResource(R.string.link_open))
                }
            OpenAction.OpenAnyway ->
                PixelButton(onClick = { actions.open(view.actionLink) }) {
                    Text(stringResource(R.string.link_open_anyway))
                }
            OpenAction.None -> Unit
        }
        val copyText = if (view.nonWeb?.dangerous == true) R.string.link_copy_text else R.string.link_copy
        PixelButton(onClick = { actions.copy(view.actionLink) }) { Text(stringResource(copyText)) }
        if (view.nonWeb == null) {
            PixelButton(onClick = { actions.share(view.actionLink) }) { Text(stringResource(R.string.link_share)) }
        }
    }
}

/** Why the verdict is what it is, the most serious first. Shows nothing without [reasons]. */
@Composable
fun Reasons(reasons: List<Reason>) {
    if (reasons.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.link_why))
        reasons.forEach { (finding, host, registrableDomain) ->
            val copy = finding.copy(host, registrableDomain)
            // Read as one: "Warning. Uses plain HTTP. Anyone on the same network…"
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                val (glyph, weight) = finding.severity.glyph()
                Icon(glyph, contentDescription = stringResource(weight), tint = MaterialTheme.colorScheme.onSurface)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        formatted(copy.title, copy.titleArgs),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        formatted(copy.text, copy.textArgs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    copy.evidence?.let {
                        Text(it, style = UrlTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
            }
        }
    }
}

private fun Severity.glyph(): Pair<ImageVector, Int> =
    when (this) {
        Severity.INFO -> PixelIcons.VerdictInfo to R.string.link_weight_note
        Severity.CAUTION -> PixelIcons.VerdictCaution to R.string.link_weight_warning
        Severity.DANGER -> PixelIcons.VerdictDanger to R.string.link_weight_danger
    }

/** A string resource with its arguments from a list. */
@Suppress("SpreadOperator") // Two short strings per reason row: copying the arguments costs nothing.
@Composable
private fun formatted(
    @StringRes id: Int,
    args: List<String>,
): String = stringResource(id, *args.toTypedArray())

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.semantics { heading() })
}
