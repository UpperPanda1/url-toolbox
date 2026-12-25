package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle

/**
 * One thing in a list: an icon on a small stepped tile, a title and a line of [details].
 *
 * @param exact the title is read letter by letter, so it is set in the font of links.
 * @param selected null while nothing is being selected; otherwise the row is a check box, and [onClick] turns it.
 * @param onSelect starts selecting with this row, when it is held.
 */
@Composable
fun TileRow(
    tile: Tile,
    title: String,
    details: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    exact: Boolean = false,
    selected: Boolean? = null,
    onSelect: (() -> Unit)? = null,
) {
    val tap =
        if (selected == null) {
            Modifier.combinedClickable(
                role = Role.Button,
                onLongClickLabel = onSelect?.let { stringResource(R.string.row_select) },
                onLongClick = onSelect,
                onClick = onClick,
            )
        } else {
            Modifier.toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() })
        }
    Row(
        modifier
            .fillMaxWidth()
            .then(if (selected == true) Modifier.background(MaterialTheme.colorScheme.surfaceContainer) else Modifier)
            .then(tap)
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        TileBox(tile, selected == true)
        Column {
            Text(
                title,
                style = if (exact) UrlTextStyle else MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val ROW_HEIGHT = 56.dp
