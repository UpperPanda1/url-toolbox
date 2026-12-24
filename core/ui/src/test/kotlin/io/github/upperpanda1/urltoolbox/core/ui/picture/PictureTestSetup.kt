package io.github.upperpanda1.urltoolbox.core.ui.picture

import android.graphics.Bitmap
import androidx.core.content.FileProvider
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** What a scanner reads in this picture, or null. Not with `PURE_BARCODE`, which refuses the drawn looks. */
internal fun Bitmap.scannedText(): String? {
    val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
    return try {
        val picture = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        QRCodeReader().decode(picture, mapOf(DecodeHintType.TRY_HARDER to true)).text
    } catch (_: ReaderException) {
        null
    }
}

/** The provider remembers its folder for as long as the process lives; under Robolectric every test gets a new one. */
internal fun forgetSharedFolders() {
    val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
    (cache.get(null) as MutableMap<*, *>).clear()
}
