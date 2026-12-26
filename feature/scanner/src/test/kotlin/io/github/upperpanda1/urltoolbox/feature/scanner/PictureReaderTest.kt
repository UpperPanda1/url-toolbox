package io.github.upperpanda1.urltoolbox.feature.scanner

import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.core.ImageProxy
import io.github.upperpanda1.urltoolbox.core.barcode.BarcodeDecoder
import io.github.upperpanda1.urltoolbox.core.barcode.DecodedBarcode
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream

/** The native reader can't run on the JVM; a stand-in shows which sizes it is given. The emulator runs the real one. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class PictureReaderTest {
    private val sizes = mutableListOf<Pair<Int, Int>>()
    private val code = DecodedBarcode("hello", BarcodeFormat.QR_CODE, isBinary = false)

    /** Finds [code] once a picture is at least [readableFrom] pixels wide. */
    private fun decoder(readableFrom: Int) =
        object : BarcodeDecoder {
            override fun decode(image: ImageProxy) = error("not a camera")

            override fun decode(bitmap: Bitmap): List<DecodedBarcode> {
                sizes += bitmap.width to bitmap.height
                return if (bitmap.width >= readableFrom) listOf(code) else emptyList()
            }
        }

    private fun png(
        width: Int,
        height: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private fun reader(
        readableFrom: Int = 0,
        open: (Uri) -> InputStream?,
    ) = ContentPictureReader(open, decoder(readableFrom), UnconfinedTestDispatcher())

    @Test
    fun smallPicture_isReadAsItIs_once() =
        runTest {
            val picture = png(300, 200)

            reader(readableFrom = 999) { picture.inputStream() }.read(Uri.EMPTY)!!.shouldBeEmpty()

            sizes shouldBe listOf(300 to 200)
        }

    @Test
    fun bigPicture_isReadSmaller_andBiggerOnlyIfThatFindsNothing() =
        runTest {
            val picture = png(3000, 2000)

            reader(readableFrom = 1000) { picture.inputStream() }.read(Uri.EMPTY) shouldBe listOf(code)
            sizes shouldBe listOf(1500 to 1000)

            sizes.clear()
            reader(readableFrom = 2000) { picture.inputStream() }.read(Uri.EMPTY) shouldBe listOf(code)
            sizes shouldBe listOf(1500 to 1000, 3000 to 2000)
        }

    @Test
    fun whatIsNoPicture_isUnreadable_notEmpty() =
        runTest {
            reader { "hello".byteInputStream() }.read(Uri.EMPTY) shouldBe null
            reader { null }.read(Uri.EMPTY) shouldBe null
            reader { throw FileNotFoundException() }.read(Uri.EMPTY) shouldBe null
            reader { throw SecurityException() }.read(Uri.EMPTY) shouldBe null
            // What another app's gallery throws when it stumbles over its own file comes through as it is.
            reader { throw IllegalStateException("their bug") }.read(Uri.EMPTY) shouldBe null
        }

    @Test
    fun reduction_keepsPicturesUnderTheLimit() {
        reduction(4000, 3000, 4_000_000) shouldBe 2
        reduction(4000, 3000, 12_500_000) shouldBe 1
        reduction(2000, 2000, 4_000_000) shouldBe 1
        reduction(2001, 2000, 4_000_000) shouldBe 2
        // Bigger than an Int can count.
        reduction(60_000, 60_000, 4_000_000) shouldBe 32
    }
}
