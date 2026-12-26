package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.VerdictColors
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.verdictColors

/**
 * A link set for reading (ui-build-plan.md §4.7): JetBrains Mono, the registrable domain bold and never
 * broken across lines, hidden characters shown as `U+XXXX` tokens in the danger colour on a Deep Plum
 * box (4.76:1, and visible on every verdict fill, the danger fill included). Long links show
 * [collapsedLines] lines with "Show all"; if the domain would be cut off, the link shows in full.
 * TalkBack reads "Link to {domain}", with an action to read the whole link.
 *
 * @param cleaned [url] with parts taken out: those are crossed out, and TalkBack's action reads this link.
 */
@Composable
fun UrlText(
    url: String,
    registrableDomain: String?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    collapsedLines: Int = DEFAULT_COLLAPSED_LINES,
    cleaned: String? = null,
) {
    val display =
        remember(url, registrableDomain, cleaned) {
            urlDisplayString(url, registrableDomain, cleaned?.let { removedParts(url, it) }.orEmpty())
        }
    val verdictColors = MaterialTheme.verdictColors
    val text = remember(display, verdictColors) { display.annotated(verdictColors) }
    var expanded by rememberSaveable(url) { mutableStateOf(false) }
    var canExpand by remember(url) { mutableStateOf(false) }

    // Folded, the domain would be cut off, so there is nothing to choose: the link stays whole.
    var staysWhole by remember(url) { mutableStateOf(false) }
    var readFull by remember(url) { mutableStateOf(false) }
    val shortDescription =
        if (display.domain != null && registrableDomain != null) {
            stringResource(R.string.url_text_link_to, registrableDomain)
        } else {
            url
        }
    val readFullLabel = stringResource(R.string.url_text_read_full)

    Column(modifier) {
        Text(
            text = text,
            style = UrlTextStyle,
            color = color,
            maxLines = if (expanded || staysWhole) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                canExpand = layout.hasVisualOverflow || layout.lineCount > collapsedLines
                if (!expanded && cutsOffDomain(layout, display, collapsedLines)) staysWhole = true
            },
            modifier =
                Modifier.semantics {
                    contentDescription = if (readFull) cleaned ?: url else shortDescription
                    if (readFull) liveRegion = LiveRegionMode.Polite
                    customActions =
                        listOf(
                            CustomAccessibilityAction(readFullLabel) {
                                readFull = true
                                true
                            },
                        )
                },
        )
        if (canExpand && !staysWhole) ShowAll(expanded, color) { expanded = !expanded }
    }
}

@Composable
private fun ShowAll(
    expanded: Boolean,
    color: Color,
    onClick: () -> Unit,
) = TextButton(onClick, colors = ButtonDefaults.textButtonColors(contentColor = color)) {
    Text(stringResource(if (expanded) R.string.url_text_show_less else R.string.url_text_show_all))
}

const val DEFAULT_COLLAPSED_LINES = 4

private fun UrlDisplay.annotated(colors: VerdictColors): AnnotatedString =
    AnnotatedString
        .Builder(text)
        .apply {
            domain?.let { addStyle(SpanStyle(fontWeight = FontWeight.Bold), it.first, it.last + 1) }
            removed.forEach {
                // Full colour on purpose: dimmed as well, it would drop below 4.5:1 on the danger red.
                addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), it.first, it.last + 1)
            }
            hidden.forEach {
                addStyle(
                    SpanStyle(color = colors.danger, background = colors.onVerdict),
                    it.first,
                    it.last + 1,
                )
            }
        }.toAnnotatedString()

/** True when the collapsed text ends before the registrable domain does. */
private fun cutsOffDomain(
    layout: TextLayoutResult,
    display: UrlDisplay,
    collapsedLines: Int,
): Boolean {
    val domain = display.domain ?: return false
    if (!layout.hasVisualOverflow) return false
    val lastLine = minOf(collapsedLines, layout.lineCount) - 1
    return domain.last >= layout.getLineEnd(lastLine, visibleEnd = true)
}
