package io.github.upperpanda1.urltoolbox.core.ui.file

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * With Android's own way to a file of another app's: what "w" and "wt" do has changed between versions (M3b plan, F9),
 * and Robolectric has only one of them. Android's window itself needs a hand on the phone.
 */
@RunWith(AndroidJUnit4::class)
class ChosenPlaceDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun aShorterFile_replacesALongerOne_andIsReadAgain() {
        val file = File(context.cacheDir, "shared/export.json").apply { parentFile!!.mkdirs() }
        file.writeText("x".repeat(200_000))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.pictures", file)
        val bytes = "short ✓".toByteArray()

        runBlocking {
            val place = ChosenPlace(context)
            assertTrue(place.writeChecked(uri, bytes))
            assertArrayEquals(bytes, file.readBytes())
            assertArrayEquals(bytes, (place.read(uri, bytes.size) as PlaceReading.Bytes).bytes)
            assertEquals(PlaceReading.TooMuch, place.read(uri, bytes.size - 1))
        }
    }
}
