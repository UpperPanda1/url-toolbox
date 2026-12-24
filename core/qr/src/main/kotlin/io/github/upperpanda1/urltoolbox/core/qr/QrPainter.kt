package io.github.upperpanda1.urltoolbox.core.qr

import io.github.upperpanda1.urltoolbox.core.model.QrLook

/** A finished picture of a code: [side] by [side] pixels, row by row, with its empty rim. */
class QrPicture(
    val side: Int,
    val argb: IntArray,
)

/**
 * Draws a code in one of three looks (ui-build-plan.md §7.4). The screen, the shared picture and the tests all use
 * these pixels, one to one: nothing is scaled afterwards, so nothing blurs.
 *
 * The colours are fixed. Scanners need dark on light, also in dark mode, and read lighter colours worse.
 */
object QrPainter {
    /** Empty squares on every side of a code. Without them scanners don't find it. */
    const val RIM = 4

    /** @param square how many pixels wide each square of [code] is. */
    fun paint(
        code: QrCode,
        look: QrLook,
        square: Int,
    ): QrPicture {
        val side = (code.size + 2 * RIM) * square
        val canvas = Canvas(side, IntArray(side * side) { WHITE })
        for (y in 0 until code.size) {
            for (x in 0 until code.size) {
                if (code.isDark(x, y)) canvas.paintSquare(code, look, square, x, y)
            }
        }
        return QrPicture(side, canvas.argb)
    }

    /** The biggest square, in whole pixels, with which [code] and its rim fit into [side] pixels; at least 1. */
    fun squareToFit(
        code: QrCode,
        side: Int,
    ): Int = (side / (code.size + 2 * RIM)).coerceAtLeast(1)

    /** The smallest square with which [code] and its rim are at least [side] pixels wide. */
    fun squareToFill(
        code: QrCode,
        side: Int,
    ): Int {
        val squares = code.size + 2 * RIM
        return ((side + squares - 1) / squares).coerceAtLeast(1)
    }

    private class Canvas(
        val side: Int,
        val argb: IntArray,
    ) {
        fun fill(
            left: Int,
            top: Int,
            size: Int,
            color: Int,
        ) {
            for (y in top until top + size) argb.fill(color, y * side + left, y * side + left + size)
        }
    }

    /** A square is drawn on a grid of 5 by 5, so a light or a cut corner is one pixel of the pixel art. */
    private fun Canvas.paintSquare(
        code: QrCode,
        look: QrLook,
        square: Int,
        x: Int,
        y: Int,
    ) {
        val left = (x + RIM) * square
        val top = (y + RIM) * square
        val step = square / GRID
        val ink = if (look == QrLook.CLASSIC) BLACK else PLUM
        when {
            look == QrLook.CLASSIC || step == 0 -> fill(left, top, square, ink)
            code.inCorner(x, y) -> {
                fill(left, top, square, ink)
                cutCorners(code, x, y, square, step)
            }
            look == QrLook.TILES -> {
                val gap = (square / GAP).coerceAtLeast(1)
                fill(left + gap, top + gap, square - 2 * gap, ink)
            }
            else -> {
                fill(left, top, square, ink)
                // In the second row and column, clear of the middle: that is the point readers look at.
                fill(left + step, top + step, step, PINK)
            }
        }
    }

    /** Takes a step off wherever this square is an outer corner, as on the app's cards and buttons. */
    private fun Canvas.cutCorners(
        code: QrCode,
        x: Int,
        y: Int,
        square: Int,
        step: Int,
    ) {
        for (down in 0..1) {
            for (right in 0..1) {
                val outer = !code.isDark(x + 2 * right - 1, y) && !code.isDark(x, y + 2 * down - 1)
                if (outer) {
                    val left = (x + RIM) * square + right * (square - step)
                    val top = (y + RIM) * square + down * (square - step)
                    fill(left, top, step, WHITE)
                }
            }
        }
    }

    private const val GRID = 5
    private const val GAP = 8
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()

    /** Plum Ink and Bubblegum (ui-ux.md §3.1). */
    private const val PLUM = 0xFF3B2A4F.toInt()
    private const val PINK = 0xFFFF8FB8.toInt()
}
