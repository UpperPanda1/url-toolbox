package io.github.upperpanda1.urltoolbox.feature.scanner

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.CameraColors
import kotlin.math.roundToInt

/**
 * The frame over the camera (ui-build-plan.md §5.3): everything outside it is dimmed, and pixel brackets mark its
 * corners. While a code is being read the brackets snap inwards and a sparkle plays, [snap] going from 0 to 1.
 */
@Composable
internal fun ViewfinderOverlay(
    frame: Dp,
    snap: () -> Float,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primaryFixed
    Canvas(modifier) {
        val side = frame.toPx().roundToInt().toFloat()
        val left = ((size.width - side) / 2).roundToInt().toFloat()
        val top = ((size.height - side) / 2).roundToInt().toFloat()
        shade(left, top, side)
        val progress = snap()
        brackets(left, top, side, inset = SNAP_DEPTH.toPx() * progress, accent)
        if (progress > 0f && progress < 1f) sparkle((progress * SPARKLE_FRAMES).toInt(), accent)
    }
}

private fun DrawScope.shade(
    left: Float,
    top: Float,
    side: Float,
) {
    val color = CameraColors.shade
    drawRect(color, Offset.Zero, Size(size.width, top))
    drawRect(color, Offset(0f, top + side), Size(size.width, size.height - top - side))
    drawRect(color, Offset(0f, top), Size(left, side))
    drawRect(color, Offset(left + side, top), Size(size.width - left - side, side))
}

/**
 * Four L shapes of square pixels around the frame's corners. They sit outside it, on the dimmed part, because the
 * picture inside can be as bright as they are.
 */
private fun DrawScope.brackets(
    left: Float,
    top: Float,
    side: Float,
    inset: Float,
    color: Color,
) {
    val thick = PIXEL.toPx()
    val arm = thick * ARM_PIXELS
    val near = inset - thick
    val far = side + thick - inset
    for (right in listOf(false, true)) {
        for (bottom in listOf(false, true)) {
            val x = left + if (right) far - arm else near
            val y = top + if (bottom) far - thick else near
            drawRect(color, Offset(x, y), Size(arm, thick))
            val upX = left + if (right) far - thick else near
            val upY = top + if (bottom) far - arm else near
            drawRect(color, Offset(upX, upY), Size(thick, arm))
        }
    }
}

/** Eight outlined pixels flying out from the middle, one step per frame, on the pixel grid like everything else. */
private fun DrawScope.sparkle(
    frame: Int,
    color: Color,
) {
    val pixel = PIXEL.toPx()
    val reach = (frame + 1) * pixel * 2
    for (x in -1..1) {
        for (y in -1..1) {
            if (x == 0 && y == 0) continue
            // Diagonal pixels lag behind, so the shape is a star and not a square.
            val distance = if (x != 0 && y != 0) reach / 2 else reach
            val at = Offset(center.x + x * distance - pixel / 2, center.y + y * distance - pixel / 2)
            val edge = pixel / PIXEL.value
            drawRect(CameraColors.backdrop, at - Offset(edge, edge), Size(pixel + 2 * edge, pixel + 2 * edge))
            drawRect(color, at, Size(pixel, pixel))
        }
    }
}

private val PIXEL = 5.dp
private const val ARM_PIXELS = 6
private val SNAP_DEPTH = 12.dp
private const val SPARKLE_FRAMES = 6
