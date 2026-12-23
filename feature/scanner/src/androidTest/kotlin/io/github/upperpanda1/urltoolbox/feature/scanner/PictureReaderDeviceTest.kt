package io.github.upperpanda1.urltoolbox.feature.scanner

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Pictures through Android's own content access and the real native reader. */
@RunWith(AndroidJUnit4::class)
class PictureReaderDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val reader = ContentPictureReader(context, Dispatchers.Default)

    private fun picture(name: String): Uri {
        val file = File(context.cacheDir, name)
        instrumentation.context.assets
            .open(name)
            .use { from -> file.outputStream().use { from.copyTo(it) } }
        return Uri.fromFile(file)
    }

    private fun read(picture: Uri) = runBlocking { reader.read(picture) }

    @Test
    fun aPicture_isRead() {
        assertEquals(1, read(picture("qr_link.png"))?.size)
    }

    @Test
    fun everyCodeInAPicture_isFound() {
        assertEquals(2, read(picture("two_codes.png"))?.size)
    }

    @Test
    fun aMissingPicture_isUnreadable() {
        assertNull(read(Uri.fromFile(File(context.cacheDir, "nothing.png"))))
    }
}
