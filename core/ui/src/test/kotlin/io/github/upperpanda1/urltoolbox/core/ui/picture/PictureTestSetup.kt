package io.github.upperpanda1.urltoolbox.core.ui.picture

import android.graphics.Bitmap
import androidx.core.content.FileProvider
import io.github.upperpanda1.urltoolbox.core.testing.scannedText

/** What a scanner reads in this picture, or null. */
internal fun Bitmap.scannedText(): String? =
    scannedText(width, height, IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) })

/** The provider remembers its folder for as long as the process lives; under Robolectric every test gets a new one. */
internal fun forgetSharedFolders() {
    val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
    (cache.get(null) as MutableMap<*, *>).clear()
}
