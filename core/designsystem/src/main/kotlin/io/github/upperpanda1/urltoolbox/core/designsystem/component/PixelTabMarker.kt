package io.github.upperpanda1.urltoolbox.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape

/**
 * Marks the selected tab with a stepped shape behind its icon, the size of Material's own pill. Material has no
 * setting for the pill's shape (M1c plan, F1), so the app hides it and draws this.
 */
fun Modifier.pixelTabMarker(color: Color): Modifier =
    drawBehind {
        val marker = Size(WIDTH.toPx(), HEIGHT.toPx())
        translate((size.width - marker.width) / 2, (size.height - marker.height) / 2) {
            drawOutline(SHAPE.createOutline(marker, layoutDirection, this), color)
        }
    }

private val SHAPE = SteppedCornerShape(steps = 1)
private val WIDTH = 56.dp
private val HEIGHT = 32.dp
