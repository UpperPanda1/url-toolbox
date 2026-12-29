package io.github.upperpanda1.urltoolbox.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/**
 * The answer for one link, the same wherever a link is shown (ui-build-plan.md §4.12, §5.4): the verdict card,
 * then Open, Copy and Share. The caller adds [Reasons] and what else it has, with its own spacing.
 *
 * @param more a [QuietAction] that belongs right under the buttons.
 */
@Composable
fun LinkAnswer(
    view: LinkView,
    actions: LinkActions,
    modifier: Modifier = Modifier,
    more: @Composable () -> Unit = {},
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
    Column {
        LinkButtons(view, actions)
        more()
    }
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
        CardContext.Remembered -> stringResource(R.string.link_remembered_message)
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
        if (view.nonWeb?.dangerous != true) {
            PixelButton(onClick = { actions.share(view.actionLink) }) { Text(stringResource(R.string.link_share)) }
        }
    }
}

/** The quiet words that take a link to the Make tab, each only where it can work, after [before]. */
@Composable
fun MakeWords(
    view: LinkView,
    onShorten: (String) -> Unit,
    onMakeCode: ((String) -> Unit)?,
    before: @Composable () -> Unit = {},
) = QuietWords {
    before()
    view.shortenLink?.let { QuietAction(stringResource(R.string.link_shorten)) { onShorten(it) } }
    if (view.codeLink != null && onMakeCode != null) {
        QuietAction(stringResource(R.string.link_make_code)) { onMakeCode(view.codeLink) }
    }
}

/**
 * Before a link is passed on as [url]: the verdict card and its reasons when it calls for care, since otherwise a card
 * would only repeat the line above it. When [url] was taken out of a redirect, so isn't what was typed, a line says so.
 */
@Composable
fun LinkWarning(
    view: LinkView,
    url: String,
    modifier: Modifier = Modifier,
) {
    if (view.verdict >= Verdict.CAUTION) {
        VerdictCard(view.verdict, url, view.cardDomain, modifier)
        Reasons(view.reasons)
    }
    TakenOutOf(view)
}

/** Which redirect the link was taken out of, if any. */
@Composable
fun TakenOutOf(view: LinkView) {
    val host = view.unwrappedFromHost ?: return
    Text(stringResource(R.string.link_unwrapped, host), style = MaterialTheme.typography.bodyMedium)
}

/** Why the verdict is what it is, the most serious first. Shows nothing without [reasons]. */
@Composable
fun Reasons(reasons: List<Reason>) {
    if (reasons.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.link_why))
        reasons.forEach { (finding, host, registrableDomain) ->
            val copy = finding.copy(host, registrableDomain)
            val (glyph, weight) = finding.severity.glyph()
            NoteRow(
                formatted(copy.title, copy.titleArgs),
                formatted(copy.text, copy.textArgs),
                glyph = glyph,
                weight = stringResource(weight),
                evidence = copy.evidence,
            )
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
