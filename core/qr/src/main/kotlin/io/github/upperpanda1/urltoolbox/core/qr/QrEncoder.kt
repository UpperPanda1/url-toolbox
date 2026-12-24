package io.github.upperpanda1.urltoolbox.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** The dark and light squares of one QR code, without the empty rim around it. */
class QrCode internal constructor(
    val size: Int,
    private val dark: BooleanArray,
) {
    /** False outside the code, where the empty rim is. */
    fun isDark(
        x: Int,
        y: Int,
    ): Boolean = x in 0 until size && y in 0 until size && dark[y * size + x]

    /** True in the three big squares by which scanners find a code. */
    fun inCorner(
        x: Int,
        y: Int,
    ): Boolean {
        val far = size - CORNER until size
        return (y in 0 until CORNER && (x in 0 until CORNER || x in far)) || (y in far && x in 0 until CORNER)
    }

    private companion object {
        const val CORNER = 7
    }
}

/** Text into a QR code, at the usual error-correction level M (15 %). */
object QrEncoder {
    /** Null when [text] is empty or too long for the biggest code: about 2,330 bytes. */
    fun encode(text: String): QrCode? {
        if (text.isEmpty()) return null
        val hints =
            buildMap<EncodeHintType, Any> {
                put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
                put(EncodeHintType.MARGIN, 0)
                // Without this ZXing writes ISO-8859-1, and every letter that has no place there becomes "?". With it
                // the code also says that it is UTF-8, which some scanners don't know, so plain ASCII goes without.
                if (text.any { it > LAST_ASCII }) put(EncodeHintType.CHARACTER_SET, Charsets.UTF_8.name())
            }
        return try {
            // Size 0: one pixel for each square.
            val squares = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
            QrCode(
                squares.width,
                BooleanArray(squares.width * squares.width) {
                    squares[
                        it % squares.width, it /
                            squares.width,
                    ]
                },
            )
        } catch (_: WriterException) {
            null
        }
    }

    private const val LAST_ASCII = '\u007F'
}
