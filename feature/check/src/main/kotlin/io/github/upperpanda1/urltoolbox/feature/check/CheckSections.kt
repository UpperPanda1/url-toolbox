package io.github.upperpanda1.urltoolbox.feature.check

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.SectionTitle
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
                    .heightIn(min = ScreenSize.touchTarget)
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
