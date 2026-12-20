package io.github.upperpanda1.urltoolbox.feature.check

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection

@Composable
internal fun Reasons(
    findings: List<Finding>,
    inspection: UrlInspection,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.check_why))
        if (findings.isEmpty()) {
            Text(stringResource(R.string.check_no_reasons), style = MaterialTheme.typography.bodyMedium)
        }
        findings.forEach { finding ->
            val copy = finding.copy(inspection.unicodeHost, inspection.registrableDomain)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Icon(
                    when (finding.severity) {
                        Severity.INFO -> PixelIcons.VerdictInfo
                        Severity.CAUTION -> PixelIcons.VerdictCaution
                        Severity.DANGER -> PixelIcons.VerdictDanger
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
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

@Composable
internal fun Cleaned(
    view: CheckView,
    onEvent: (CheckEvent) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        view.unwrappedFromHost?.let {
            Text(stringResource(R.string.check_unwrapped, it), style = MaterialTheme.typography.bodyMedium)
        }
        if (view.removed.isEmpty()) return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(
                pluralStringResource(R.plurals.check_cleaned, view.removed.size, view.removed.size),
                Modifier.weight(1f),
            )
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.check_cleaned_hide else R.string.check_cleaned_show))
            }
        }
        if (expanded) {
            view.removed.forEach { param ->
                val description = stringResource(R.string.check_put_back_description, param.name)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${param.name} = ${param.value}",
                        style = UrlTextStyle,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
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
