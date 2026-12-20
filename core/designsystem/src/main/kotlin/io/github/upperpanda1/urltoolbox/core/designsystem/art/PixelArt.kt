package io.github.upperpanda1.urltoolbox.core.designsystem.art

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.pixelRuns
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.rect

/** Pixel art such as Linky is drawn on a 24 × 24 grid (ui-build-plan.md §4.6). */
internal const val ART_GRID = 24

internal const val INK = 'o'
internal const val FILL = 'f'
private const val EMPTY = '.'

/**
 * A two-colour picture from [rows] of `o` (ink), `f` (fill) and `.` (empty), top to bottom. Unlike a
 * pixel icon, it isn't tinted as one colour: the caller picks both colours when it draws.
 */
@Immutable
internal class PixelArt(
    val name: String,
    val rows: List<String>,
) {
    init {
        require(rows.size == ART_GRID) { "$name: needs $ART_GRID rows, has ${rows.size}" }
        rows.forEachIndexed { index, row ->
            require(row.length == ART_GRID) { "$name: row $index needs $ART_GRID pixels, has ${row.length}" }
            require(row.all { it == INK || it == FILL || it == EMPTY }) {
                "$name: row $index may only contain '$INK', '$FILL' and '$EMPTY'"
            }
        }
        require(rows.any { INK in it }) { "$name: has no ink" }
    }

    /** One path per colour, fill first so the ink sits on top; adjacent pixels merge into one rectangle. */
    fun toImageVector(
        ink: Color,
        fill: Color,
        size: Dp,
    ): ImageVector {
        val builder =
            ImageVector.Builder(
                name = name,
                defaultWidth = size,
                defaultHeight = size,
                viewportWidth = ART_GRID.toFloat(),
                viewportHeight = ART_GRID.toFloat(),
            )
        val fillRuns = pixelRuns(rows, FILL)
        if (fillRuns.isNotEmpty()) builder.path(fill = SolidColor(fill)) { fillRuns.forEach { rect(it) } }
        builder.path(fill = SolidColor(ink)) { pixelRuns(rows, INK).forEach { rect(it) } }
        return builder.build()
    }
}
