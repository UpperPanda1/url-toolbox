package io.github.upperpanda1.urltoolbox.core.qr

import com.google.zxing.EncodeHintType
import com.google.zxing.Writer
import com.google.zxing.WriterException
import com.google.zxing.aztec.AztecWriter
import com.google.zxing.datamatrix.DataMatrixWriter
import com.google.zxing.oned.CodaBarWriter
import com.google.zxing.oned.Code128Writer
import com.google.zxing.oned.Code39Writer
import com.google.zxing.oned.Code93Writer
import com.google.zxing.oned.EAN13Writer
import com.google.zxing.oned.EAN8Writer
import com.google.zxing.oned.ITFWriter
import com.google.zxing.oned.UPCAWriter
import com.google.zxing.oned.UPCEWriter
import com.google.zxing.pdf417.encoder.PDF417
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat

/** The dark and light squares of one barcode, without the empty rim around it. */
class Barcode internal constructor(
    val width: Int,
    val height: Int,
    /** Bars only: a single row, to be drawn as high as there is room. */
    val isLinear: Boolean,
    private val dark: BooleanArray,
) {
    fun isDark(
        x: Int,
        y: Int,
    ): Boolean = dark[y * width + x]
}

/**
 * A scanned barcode's text back into the same kind of barcode, for a till or a gate. A code that looks right and is
 * refused there is worse than none, so there is only one when its bars will say exactly what was scanned.
 */
object BarcodeEncoder {
    /** Null for a kind this can't draw, and for a text that isn't, or may not be, all of what the code said. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun encode(
        text: String,
        format: BarcodeFormat,
    ): Barcode? {
        if (!text.isWhatTheCodeSaid() || !text.fits(format)) return null
        return try {
            val code =
                if (format == BarcodeFormat.PDF_417) {
                    pdf417(text)
                } else {
                    writerOf(format)?.let { written(it, text, format) }
                }
            code?.takeUnless { it.isLinear && it.width > MAX_BARS }
        } catch (_: WriterException) {
            null
        } catch (_: RuntimeException) {
            // ZXing's answers to a wrong check digit, to a letter the kind doesn't have, and where it lost its way (it
            // throws IllegalStateException then). The text comes from a stranger's code: no picture, but no crash.
            null
        }
    }

    private fun writerOf(format: BarcodeFormat): Writer? =
        when (format) {
            BarcodeFormat.EAN_13 -> EAN13Writer()
            BarcodeFormat.EAN_8 -> EAN8Writer()
            BarcodeFormat.UPC_A -> UPCAWriter()
            BarcodeFormat.UPC_E -> UPCEWriter()
            BarcodeFormat.CODE_128 -> Code128Writer()
            BarcodeFormat.CODE_39 -> Code39Writer()
            BarcodeFormat.CODE_93 -> Code93Writer()
            BarcodeFormat.CODABAR -> CodaBarWriter()
            BarcodeFormat.ITF -> ITFWriter()
            BarcodeFormat.DATA_MATRIX -> DataMatrixWriter()
            BarcodeFormat.AZTEC -> AztecWriter()
            // A QR code has its own encoder and looks. ZXing has no writer for the others.
            else -> null
        }

    private fun written(
        writer: Writer,
        text: String,
        format: BarcodeFormat,
    ): Barcode {
        // Size 0: one pixel for each square.
        val squares =
            writer.encode(
                text,
                com.google.zxing.BarcodeFormat
                    .valueOf(format.name),
                0,
                0,
                mapOf(
                    EncodeHintType.MARGIN to 0,
                ),
            )
        val dark = BooleanArray(squares.width * squares.height) { squares[it % squares.width, it / squares.width] }
        return Barcode(squares.width, squares.height, format !in IN_SQUARES, dark)
    }

    /** By way of the encoder itself: the writer around it turns some codes by 90 degrees. */
    private fun pdf417(text: String): Barcode {
        val encoder = PDF417()
        encoder.generateBarcodeLogic(text, PDF_417_ERROR_LEVEL)
        // From the bottom up.
        val rows = encoder.barcodeMatrix.getScaledMatrix(1, PDF_417_ROW).reversed()
        val width = rows.first().size
        return Barcode(
            width,
            rows.size,
            false,
            BooleanArray(width * rows.size) { rows[it / width][it % width] == DARK },
        )
    }

    /**
     * False for the reader's words for what a person can't read: `(01)…` for GS1 fields, `[)>` for the envelope of
     * ISO 15434, `<GS>` and `<U+80>` for control characters and bytes (M7b plan, F2). And for letters beyond ASCII, of
     * which nobody knows any more how the code wrote them.
     */
    private fun String.isWhatTheCodeSaid(): Boolean =
        all { it in ' '..'~' || it in "\t\r\n" } &&
            !GS1_FIELD.matchesAt(this, 0) &&
            !startsWith("[)>") &&
            !CONTROL_CHARACTER.containsMatchIn(this)

    /** Lengths are exact, because ZXing would add a missing check digit or Codabar's first and last letter. */
    private fun String.fits(format: BarcodeFormat): Boolean =
        when (format) {
            BarcodeFormat.EAN_13 -> length == EAN_13_DIGITS
            BarcodeFormat.UPC_A -> length == UPC_A_DIGITS
            BarcodeFormat.EAN_8, BarcodeFormat.UPC_E -> length == SHORT_DIGITS
            BarcodeFormat.CODABAR -> length in 2..MAX_IN_BARS && first() in 'A'..'D' && last() in 'A'..'D'
            BarcodeFormat.CODE_39 -> length in 1..MAX_IN_BARS && !CODE_32.matches(this)
            in IN_SQUARES -> length in 1..MAX_IN_SQUARES
            else -> length in 1..MAX_IN_BARS
        }

    private val IN_SQUARES = setOf(BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC, BarcodeFormat.PDF_417)

    private val GS1_FIELD = Regex("""\(\d{2,4}\)""")
    private val CONTROL_CHARACTER =
        Regex(
            "<(?:NUL|SOH|STX|ETX|EOT|ENQ|ACK|BEL|BS|HT|LF|VT|FF|CR|SO|SI|DLE|DC[1-4]|NAK|SYN|ETB|CAN|EM|SUB|ESC|" +
                "FS|GS|RS|US|DEL|U\\+[0-9A-F]+)>",
        )

    /** How the reader writes the number of an Italian medicine; the bars hold six letters that stand for it. */
    private val CODE_32 = Regex("""A\d{9}""")

    private const val EAN_13_DIGITS = 13
    private const val UPC_A_DIGITS = 12
    private const val SHORT_DIGITS = 8

    /** The most that Code 128 is made for. */
    private const val MAX_IN_BARS = 80

    /** So that along the screen of a usual phone, 660 dp beside the words, no bar is thinner than 1 dp. */
    private const val MAX_BARS = 638
    private const val MAX_IN_SQUARES = 500

    /** 8 of each block's words can be wrong; the usual one for short texts. */
    private const val PDF_417_ERROR_LEVEL = 2

    /** A row is three times as high as its thinnest bar is wide, the least that the standard allows. */
    private const val PDF_417_ROW = 3
    private const val DARK: Byte = 1
}
