package io.github.upperpanda1.urltoolbox.core.qr

/** A finished picture of a barcode, [width] by [height] pixels, row by row, with its empty rim. */
class BarcodePicture(
    val width: Int,
    val height: Int,
    val argb: IntArray,
)

/** Draws a barcode black on white in whole pixels, as [QrPainter] draws a QR code: nothing is scaled, nothing blurs. */
object BarcodePainter {
    /**
     * The biggest picture of [code] in a room of [width] by [height] pixels, or null when it doesn't fit.
     *
     * @param thinnest how many pixels wide a bar has to be to be read easily. When it would be thinner and gets thicker
     *   that way, the bars run along the long side: whoever holds the phone turns it.
     */
    fun paint(
        code: Barcode,
        width: Int,
        height: Int,
        thinnest: Int,
    ): BarcodePicture? {
        val across = squareToFit(code, width, height)
        val along = squareToFit(code, height, width)
        return if (across < thinnest && along > across) {
            draw(code, along, width).turned()
        } else {
            draw(code, across, height).takeIf { across > 0 }
        }
    }

    /** 0 when there is no room even for the smallest. */
    private fun squareToFit(
        code: Barcode,
        width: Int,
        height: Int,
    ): Int {
        val rows = if (code.isLinear) 1 else code.height + 2 * RIM
        return minOf(width / code.wide, height / rows)
    }

    private val Barcode.rim get() = if (isLinear) RIM_OF_BARS else RIM
    private val Barcode.wide get() = width + 2 * rim

    /** @param room how high bars can be. */
    private fun draw(
        code: Barcode,
        square: Int,
        room: Int,
    ): BarcodePicture {
        val width = code.wide * square
        val height = if (code.isLinear) minOf(room, width * 2 / BARS_SHAPE) else (code.height + 2 * RIM) * square
        val argb = IntArray(width * height) { WHITE }
        for (y in 0 until height) {
            val row = if (code.isLinear) 0 else y / square - RIM
            if (row !in 0 until code.height) continue
            for (x in 0 until code.width) {
                val left = y * width + (x + code.rim) * square
                if (code.isDark(x, row)) argb.fill(BLACK, left, left + square)
            }
        }
        return BarcodePicture(width, height, argb)
    }

    /** By a quarter, clockwise. */
    private fun BarcodePicture.turned(): BarcodePicture =
        BarcodePicture(height, width, IntArray(argb.size) { argb[(height - 1 - it % height) * width + it / height] })

    /** Empty squares on every side. A QR code wants four, the others less. */
    private const val RIM = 4

    /** And beside bars, where an EAN-13 wants eleven and the others ten. */
    private const val RIM_OF_BARS = 11

    /** Bars are two fifths as high as the picture is wide: enough to aim at, and room for the number. */
    private const val BARS_SHAPE = 5
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()
}
