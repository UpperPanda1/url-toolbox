package io.github.upperpanda1.urltoolbox.core.testing

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.io.File
import javax.imageio.ImageIO

/**
 * What a scanner reads in this picture, or null. Not with `PURE_BARCODE`: that mode expects plain squares and refuses
 * the drawn looks, which every scanner reads (M4a plan, F9).
 */
fun scannedText(
    width: Int,
    height: Int,
    argb: IntArray,
): String? =
    try {
        val picture = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, argb)))
        QRCodeReader().decode(picture, mapOf(DecodeHintType.TRY_HARDER to true)).text
    } catch (_: ReaderException) {
        null
    }

/** The same for a screenshot: a code that looks right and can't be read is worthless. */
fun scannedText(png: File): String? {
    val image = ImageIO.read(png)
    return scannedText(
        image.width,
        image.height,
        image.getRGB(0, 0, image.width, image.height, null, 0, image.width),
    )
}

/** The kind and text of any barcode in a screenshot, by the names of ZXing, which are ours as well. */
fun scannedBarcode(png: File): Pair<String, String>? {
    val image = ImageIO.read(png)
    val argb = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
    return try {
        val picture = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, argb)))
        MultiFormatReader().decode(picture, mapOf(DecodeHintType.TRY_HARDER to true)).let {
            it.barcodeFormat.name to it.text
        }
    } catch (_: ReaderException) {
        null
    }
}
