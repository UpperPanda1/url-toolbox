package io.github.upperpanda1.urltoolbox.core.designsystem.art

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.pixelRuns
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.rect

internal const val INK = 'o'
internal const val FILL = 'f'
internal const val DOT = 'd'
private const val EMPTY = '.'

/**
 * A picture from equally long [rows] of `o` (ink), `f` (fill), `d` (a dot that stands free of the ink) and `.`
 * (empty), top to bottom. Unlike a pixel icon, it isn't tinted as one colour: the caller picks the colours.
 */
@Immutable
internal class PixelArt(
    val name: String,
    val rows: List<String>,
) {
    init {
        require(rows.isNotEmpty() && rows.all { it.length == rows[0].length }) { "$name: rows differ in length" }
        require(rows.all { row -> row.all { it == INK || it == FILL || it == DOT || it == EMPTY } }) {
            "$name: rows may only contain '$INK', '$FILL', '$DOT' and '$EMPTY'"
        }
        require(rows.any { INK in it }) { "$name: has no ink" }
    }

    /** One path per colour, fill first so the ink sits on top; adjacent pixels merge into one rectangle. */
    fun toImageVector(
        ink: Color,
        fill: Color,
        dot: Color,
        pixel: Dp,
    ): ImageVector {
        val width = rows[0].length
        val builder =
            ImageVector.Builder(
                name = name,
                defaultWidth = pixel * width,
                defaultHeight = pixel * rows.size,
                viewportWidth = width.toFloat(),
                viewportHeight = rows.size.toFloat(),
            )
        for ((mark, color) in listOf(FILL to fill, INK to ink, DOT to dot)) {
            val runs = pixelRuns(rows, mark)
            if (runs.isNotEmpty()) builder.path(fill = SolidColor(color)) { runs.forEach { rect(it) } }
        }
        return builder.build()
    }
}
