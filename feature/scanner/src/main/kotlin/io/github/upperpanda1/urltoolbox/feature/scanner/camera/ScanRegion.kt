package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A part of a camera frame, in the frame's own pixels. */
data class Region(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/** The camera view on screen and the square frame in its centre, in the same unit. */
data class Viewfinder(
    val viewWidth: Float,
    val viewHeight: Float,
    val frame: Float,
)

/**
 * The part of a camera frame that the square on screen covers, plus [margin] on each side, as a share of the
 * square: hands shake, and a code that touches the frame should count.
 *
 * The preview fills the view and is cut off where it is too long (a centred crop), and the square sits in the
 * view's centre, so the region is centred too. [rotationDegrees] is how far the frame must be turned to stand
 * upright: at 90 and 270 its width is the screen's height, which for a square changes only the scale.
 */
fun scanRegion(
    imageWidth: Int,
    imageHeight: Int,
    rotationDegrees: Int,
    viewfinder: Viewfinder,
    margin: Float = MARGIN,
): Region {
    val turned = rotationDegrees % HALF_TURN != 0
    val uprightWidth = if (turned) imageHeight else imageWidth
    val uprightHeight = if (turned) imageWidth else imageHeight
    // Screen units per image pixel when the picture covers the whole view.
    val scale = max(viewfinder.viewWidth / uprightWidth, viewfinder.viewHeight / uprightHeight)
    val wanted = viewfinder.frame * (1 + 2 * margin) / scale
    val visible = min(viewfinder.viewWidth, viewfinder.viewHeight) / scale
    if (!wanted.isFinite() || wanted < 1) return Region(0, 0, imageWidth, imageHeight)
    val side = min(wanted, visible).roundToInt().coerceAtMost(min(imageWidth, imageHeight))
    val left = (imageWidth - side) / 2
    val top = (imageHeight - side) / 2
    return Region(left, top, left + side, top + side)
}

private const val HALF_TURN = 180
private const val MARGIN = 0.15f
