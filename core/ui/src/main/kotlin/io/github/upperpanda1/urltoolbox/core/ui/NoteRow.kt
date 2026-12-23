package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle

/**
 * One thing to know, with its glyph: a reason for a verdict, or why something can't be done. TalkBack reads it as one:
 * "Warning. Uses plain HTTP. Anyone on the same network…"
 *
 * @param weight how serious it is, in a word, for TalkBack.
 * @param evidence the part of a link it is about, as written.
 */
@Composable
fun NoteRow(
    title: String,
    text: String?,
    modifier: Modifier = Modifier,
    glyph: ImageVector = PixelIcons.VerdictInfo,
    weight: String? = null,
    evidence: String? = null,
) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(glyph, contentDescription = weight, tint = MaterialTheme.colorScheme.onSurface)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            text?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            evidence?.let {
                Text(it, style = UrlTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}
