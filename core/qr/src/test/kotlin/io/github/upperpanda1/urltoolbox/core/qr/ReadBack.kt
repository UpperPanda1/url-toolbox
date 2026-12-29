package io.github.upperpanda1.urltoolbox.core.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.Result
import com.google.zxing.common.DecoderResult
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.decoder.Decoder
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat

/**
 * What ZXing's reader finds in a picture, or null. Never with `PURE_BARCODE`: that mode expects plain squares and
 * refuses the drawn looks, which every scanner reads (M4a plan, F9).
 */
internal fun readPicture(
    side: Int,
    argb: IntArray,
): Result? =
    try {
        val picture = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, argb)))
        QRCodeReader().decode(picture, mapOf(DecodeHintType.TRY_HARDER to true))
    } catch (_: ReaderException) {
        null
    }

/**
 * What the squares themselves say. Not by way of a picture: ZXing's reader doesn't find about one in a hundred big
 * codes in a picture, although their squares are right (measured), so a test of random texts would fail by chance.
 */
internal fun QrCode.read(): DecoderResult =
    Decoder().decode(Array(size) { y -> BooleanArray(size) { x -> isDark(x, y) } })

/**
 * What ZXing's readers find in a picture of a barcode: its kind and text.
 *
 * @param only look for this kind alone. In a few of thousands of ITFs, `54309445430944` for one, ZXing sees an EAN-8
 *   in the middle; the scanner's own reader doesn't [measured].
 */
internal fun readPicture(
    picture: BarcodePicture,
    only: BarcodeFormat? = null,
): Pair<BarcodeFormat, String>? =
    try {
        val source = RGBLuminanceSource(picture.width, picture.height, picture.argb)
        val kinds =
            only?.let {
                listOf(
                    com.google.zxing.BarcodeFormat
                        .valueOf(it.name),
                )
            }
        val hints =
            mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.RETURN_CODABAR_START_END to true) +
                listOfNotNull(kinds?.let { DecodeHintType.POSSIBLE_FORMATS to it })
        MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).let {
            BarcodeFormat.valueOf(it.barcodeFormat.name) to it.text
        }
    } catch (_: ReaderException) {
        null
    }

/** The code for [text], drawn, and read again. */
internal fun readBack(
    text: String,
    format: BarcodeFormat,
    only: BarcodeFormat? = null,
): Pair<BarcodeFormat, String>? {
    val code = BarcodeEncoder.encode(text, format) ?: return null
    // Four pixels a bar, whatever its length.
    val width = (code.width + 22) * 4
    return BarcodePainter.paint(code, width, maxOf(width, (code.height + 8) * 4), thinnest = 1)?.let {
        readPicture(it, only)
    }
}
