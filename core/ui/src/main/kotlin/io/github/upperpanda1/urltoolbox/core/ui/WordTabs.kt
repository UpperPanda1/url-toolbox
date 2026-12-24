package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/**
 * The halves of a tab, as words of which one is chosen (ui-build-plan.md §7.3). The chosen one has the marker of the
 * tabs below: the same shape, colour and height. A word is as high as its marker, and Compose lets a finger miss it
 * by up to 8 dp, so each is 48 dp to the touch. In big fonts they wrap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordTabs(
    words: List<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
) = FlowRow(
    Modifier.selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    val colors = MaterialTheme.colorScheme
    words.forEachIndexed { index, word ->
        val isChosen = index == chosen
        Box(
            Modifier
                .clip(SteppedCornerShape(steps = 1))
                .background(if (isChosen) colors.secondaryContainer else Color.Transparent)
                .selectable(isChosen, role = Role.Tab) { onChoose(index) }
                .heightIn(min = MARKER_HEIGHT)
                .padding(horizontal = Spacing.m),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                word,
                style = MaterialTheme.typography.titleMedium,
                color = if (isChosen) colors.onSecondaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}

/** As high as the marker of the tabs (`pixelTabMarker`). */
private val MARKER_HEIGHT = 32.dp
