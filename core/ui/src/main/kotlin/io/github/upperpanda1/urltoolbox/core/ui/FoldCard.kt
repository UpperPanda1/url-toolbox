package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/**
 * A section on a faint card that grows with what it holds and folds to its title (ui-ux.md §3.6). The whole
 * state is the caller's, so it can be kept across a rotation. A [summary] stays when the card is folded.
 */
@Composable
fun FoldCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    summary: AnnotatedString? = null,
    content: @Composable () -> Unit,
) {
    val action = stringResource(if (expanded) R.string.fold_hide else R.string.fold_show)
    val actionDescription =
        stringResource(if (expanded) R.string.fold_hide_section else R.string.fold_show_section, title)
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, SteppedCornerShape(steps = 1))
            .animateContentSize()
            .padding(start = Spacing.m, end = Spacing.xs, bottom = if (expanded) Spacing.m else Spacing.none),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = onToggle, modifier = Modifier.semantics { contentDescription = actionDescription }) {
                Text(action)
            }
        }
        summary?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = Spacing.s, bottom = Spacing.m),
            )
        }
        if (expanded) content()
    }
}
