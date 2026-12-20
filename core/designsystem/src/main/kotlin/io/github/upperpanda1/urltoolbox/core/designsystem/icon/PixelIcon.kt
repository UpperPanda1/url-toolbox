package io.github.upperpanda1.urltoolbox.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Pixel icons are drawn on a 16 × 16 grid and shown at 24 dp (ui-build-plan.md §2.5). */
internal const val PIXEL_GRID = 16
private const val ICON_SIZE_DP = 24

/** A horizontal run of filled pixels in one row of the grid. */
internal data class PixelRun(
    val row: Int,
    val start: Int,
    val length: Int,
)

/**
 * Builds an icon from [rows] of `#` (filled) and `.` (empty), top to bottom. Adjacent pixels in a
 * row are merged into one rectangle, so the path stays small. The fill is black; `Icon` tints it.
 * Set [autoMirror] for directional icons (such as Back) so they flip in right-to-left layouts.
 */
fun pixelIcon(
    name: String,
    rows: List<String>,
    autoMirror: Boolean = false,
): ImageVector {
    require(rows.size == PIXEL_GRID) { "$name: needs $PIXEL_GRID rows, has ${rows.size}" }
    rows.forEachIndexed { index, row ->
        require(row.length == PIXEL_GRID) { "$name: row $index needs $PIXEL_GRID pixels, has ${row.length}" }
        require(row.all { it == '#' || it == '.' }) { "$name: row $index may only contain '#' and '.'" }
    }
    val runs = pixelRuns(rows)
    require(runs.isNotEmpty()) { "$name: has no filled pixels" }
    return ImageVector
        .Builder(
            name = name,
            defaultWidth = ICON_SIZE_DP.dp,
            defaultHeight = ICON_SIZE_DP.dp,
            viewportWidth = PIXEL_GRID.toFloat(),
            viewportHeight = PIXEL_GRID.toFloat(),
            autoMirror = autoMirror,
        ).path(fill = SolidColor(Color.Black)) {
            runs.forEach { rect(it) }
        }.build()
}

internal fun PathBuilder.rect(run: PixelRun) {
    moveTo(run.start.toFloat(), run.row.toFloat())
    horizontalLineToRelative(run.length.toFloat())
    verticalLineToRelative(1f)
    horizontalLineToRelative(-run.length.toFloat())
    close()
}

/** Splits each row into runs of consecutive [filled] pixels, in reading order. */
internal fun pixelRuns(
    rows: List<String>,
    filled: Char = '#',
): List<PixelRun> =
    buildList {
        rows.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                if (row[x] == filled) {
                    val start = x
                    while (x < row.length && row[x] == filled) x++
                    add(PixelRun(row = y, start = start, length = x - start))
                } else {
                    x++
                }
            }
        }
    }
