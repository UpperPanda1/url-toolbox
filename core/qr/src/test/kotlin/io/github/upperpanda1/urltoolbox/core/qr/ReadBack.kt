package io.github.upperpanda1.urltoolbox.core.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.Result
import com.google.zxing.common.DecoderResult
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.decoder.Decoder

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
 * What the squares themselves say. Not by way of a picture: ZXing's reader doesn't find about one in a hundred big codes
 * in a picture, although their squares are right (measured), which would make a test of random texts fail by chance.
 */
internal fun QrCode.read(): DecoderResult =
    Decoder().decode(Array(size) { y -> BooleanArray(size) { x -> isDark(x, y) } })
