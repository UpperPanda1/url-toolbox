package io.github.upperpanda1.urltoolbox.core.designsystem.shape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The pixel signature shape: every corner cut as a staircase of [steps] steps, each [step] wide and
 * tall. Two steps for the verdict card, scan viewfinder and QR frame; one for keys, fold cards and the tab marker
 * (ui-ux.md §3.3, §3.6).
 * Shapes too small to hold the corners fall back to a plain rectangle.
 */
@Immutable
class SteppedCornerShape(
    private val step: Dp = 4.dp,
    private val steps: Int = 2,
) : Shape {
    init {
        require(steps > 0) { "steps must be positive, was $steps" }
        require(step > 0.dp) { "step must be positive, was $step" }
    }

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val stepPx = snapStepToPixels(with(density) { step.toPx() })
        val depth = stepPx * steps
        if (size.width < 2 * depth || size.height < 2 * depth) {
            return Outline.Rectangle(size.toRect())
        }
        val points = steppedOutlinePoints(size.width, size.height, stepPx, steps)
        val path =
            Path().apply {
                moveTo(points.first().x, points.first().y)
                for (point in points.drop(1)) lineTo(point.x, point.y)
                close()
            }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is SteppedCornerShape && other.step == step && other.steps == steps

    override fun hashCode(): Int = 31 * step.hashCode() + steps

    override fun toString(): String = "SteppedCornerShape(step=$step, steps=$steps)"
}

private fun Size.toRect() =
    androidx.compose.ui.geometry
        .Rect(0f, 0f, width, height)

/** Rounds a step to whole pixels (at least one) so the staircase stays crisp at any density. */
internal fun snapStepToPixels(stepPx: Float): Float = max(1, stepPx.roundToInt()).toFloat()

/**
 * Vertices of the stepped outline, clockwise from the top-left corner's lowest point. Each corner
 * contributes `2 × steps + 1` points; the straight edges join consecutive corners.
 */
internal fun steppedOutlinePoints(
    width: Float,
    height: Float,
    step: Float,
    steps: Int,
): List<Offset> {
    val depth = step * steps
    val corner = ArrayList<Offset>(2 * steps + 1)
    // Top-left staircase in local coordinates, from (0, depth) up to (depth, 0).
    for (i in 0 until steps) {
        val y = depth - i * step
        corner += Offset(i * step, y)
        corner += Offset((i + 1) * step, y)
    }
    corner += Offset(depth, 0f)
    return buildList(4 * corner.size) {
        corner.forEach { add(it) } // top-left
        corner.reversed().forEach { add(Offset(width - it.x, it.y)) } // top-right
        corner.forEach { add(Offset(width - it.x, height - it.y)) } // bottom-right
        corner.reversed().forEach { add(Offset(it.x, height - it.y)) } // bottom-left
    }
}
