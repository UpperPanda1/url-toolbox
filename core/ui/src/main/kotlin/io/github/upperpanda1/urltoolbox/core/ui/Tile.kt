package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.LabelColors
import io.github.upperpanda1.urltoolbox.core.model.LabelColor

/** What the small stepped tile of a [TileRow] shows. */
data class Tile(
    val icon: ImageVector,
    val description: String? = null,
    val label: LabelColor? = null,
)

@Composable
internal fun TileBox(
    tile: Tile,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val (fill, ink) =
        when {
            selected -> scheme.primary to scheme.onPrimary
            tile.label != null -> tile.label.look().color to LabelColors.onLabel
            else -> scheme.surfaceContainerHigh to LocalContentColor.current
        }
    val label = tile.label?.let { stringResource(R.string.label_description, stringResource(it.look().name)) }
    val description = listOfNotNull(tile.description, label).joinToString().ifEmpty { null }
    Box(
        Modifier.size(TILE).background(fill, SteppedCornerShape(steps = 1)).semantics {
            description?.let { contentDescription = it }
        },
        contentAlignment = Alignment.Center,
    ) { Icon(if (selected) PixelIcons.Tick else tile.icon, contentDescription = null, tint = ink) }
}

private val TILE = 40.dp
