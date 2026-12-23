package io.github.upperpanda1.urltoolbox.feature.check

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.RemovedParam
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.copy
import io.github.upperpanda1.urltoolbox.core.ui.look
import io.github.upperpanda1.urltoolbox.core.url.webHostOf

/** "3 links in this text": one row per link with its verdict's glyph, the most worrying first. */
@Composable
internal fun LinkPicker(
    result: CheckResult.Checked,
    onEvent: (CheckEvent) -> Unit,
) {
    val count = result.links.size
    Column(Modifier.selectableGroup()) {
        SectionTitle(
            pluralStringResource(R.plurals.check_links, count, count),
            Modifier.padding(bottom = Spacing.s),
        )
        result.links.forEachIndexed { index, link ->
            val selected = index == result.selected
            val shape = SteppedCornerShape(steps = 1)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { onEvent(CheckEvent.LinkSelected(index)) }
                    .heightIn(min = TOUCH_TARGET)
                    .padding(horizontal = Spacing.m, vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                val look = requireNotNull(link.verdict).look()
                Icon(look.glyph, contentDescription = stringResource(look.word))
                Text(
                    siteName(link),
                    style = UrlTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The whole host, so the reader finds it in the text, with the domain that counts in bold. */
private fun siteName(link: UrlInspection): AnnotatedString {
    val imitates = link.findings.any { it.kind == FindingKind.PUNYCODE_HOST && it.severity > Severity.INFO }
    // A name that passes for a Latin one would look just like the real thing here, so it shows as written.
    val host =
        (if (imitates) link.cleanedUrl?.let(::webHostOf) else link.unicodeHost)
            ?: return AnnotatedString(link.url.orEmpty())
    val labels = link.registrableDomain?.split('.')?.size ?: 0
    val domain = host.split('.').takeLast(labels).joinToString(".")
    return buildAnnotatedString {
        append(host.removeSuffix(domain))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(domain) }
    }
}

@Composable
internal fun Reasons(reasons: List<Reason>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.check_why))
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
        Severity.INFO -> PixelIcons.VerdictInfo to R.string.check_weight_note
        Severity.CAUTION -> PixelIcons.VerdictCaution to R.string.check_weight_warning
        Severity.DANGER -> PixelIcons.VerdictDanger to R.string.check_weight_danger
    }

/** The parts cleaning took out, each with Put back. The card crosses out the same parts. */
@Composable
internal fun Cleaned(
    removed: List<RemovedParam>,
    onEvent: (CheckEvent) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    FoldCard(
        title = pluralStringResource(R.plurals.check_cleaned, removed.size, removed.size),
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        removed.forEach { param ->
            val description = stringResource(R.string.check_put_back_description, param.name)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (param.value.isEmpty()) param.name else "${param.name} = ${param.value}",
                    style = UrlTextStyle,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = { onEvent(CheckEvent.PutBack(param.name)) },
                    modifier = Modifier.semantics { contentDescription = description },
                ) { Text(stringResource(R.string.check_put_back)) }
            }
        }
        Text(
            stringResource(R.string.check_cleaned_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A string resource with its arguments from a list. */
@Suppress("SpreadOperator") // Two short strings per reason row: copying the arguments costs nothing.
@Composable
private fun formatted(
    @StringRes id: Int,
    args: List<String>,
): String = stringResource(id, *args.toTypedArray())

@Composable
internal fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.semantics { heading() })
}

internal val TOUCH_TARGET = 48.dp
