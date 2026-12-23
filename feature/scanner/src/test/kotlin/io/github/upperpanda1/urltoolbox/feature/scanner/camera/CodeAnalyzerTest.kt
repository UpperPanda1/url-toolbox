package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import io.github.upperpanda1.urltoolbox.core.barcode.BarcodeDecoder
import io.github.upperpanda1.urltoolbox.core.barcode.DecodedBarcode
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CodeAnalyzerTest {
    private val code = DecodedBarcode("hello", BarcodeFormat.QR_CODE, isBinary = false)
    private var now = 0L
    private var closed = 0
    private var crop: Rect? = null
    private var decodes: () -> List<DecodedBarcode> = { emptyList() }
    private val results = mutableListOf<FrameResult>()

    private val decoder =
        object : BarcodeDecoder {
            override fun decode(image: ImageProxy) = decodes()

            override fun decode(bitmap: Bitmap) = error("not a picture")
        }
    private val analyzer = CodeAnalyzer(decoder, { Viewfinder(400f, 800f, 250f) }, { now }, results::add)

    /** Only what the analyser uses; anything else fails the test. */
    private inline fun <reified T : Any> stub(crossinline answer: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            answer(method.name, args ?: emptyArray())
        } as T

    private fun frame(): ImageProxy {
        val info = stub<ImageInfo> { name, _ -> if (name == "getRotationDegrees") 90 else error(name) }
        return stub { name, args ->
            when (name) {
                "getWidth" -> 1280
                "getHeight" -> 960
                "getImageInfo" -> info
                "setCropRect" -> crop = args[0] as Rect
                "close" -> closed++
                else -> error(name)
            }
        }
    }

    @Test
    fun analyze_readsOnlyWhatTheFrameCovers_andReportsIt() {
        decodes = {
            now += 12
            listOf(code)
        }
        now = 1_000

        analyzer.analyze(frame())

        // 250 and 15 % on each side are 325; at 0.625 that is 520 pixels, centred.
        crop shouldBe Rect(380, 220, 900, 740)
        results shouldBe listOf(FrameResult(code, at = 1_000, readMs = 12))
        closed shouldBe 1
    }

    /** A frame that isn't closed stops the camera for good, so skipped ones are closed too. */
    @Test
    fun analyze_framesInBetween_areClosedUnread() {
        var reads = 0
        decodes = {
            reads++
            emptyList()
        }

        repeat(10) {
            now = it * 33L
            analyzer.analyze(frame())
        }

        closed shouldBe 10
        reads shouldBe 3
        results.all { it.code == null } shouldBe true
    }

    @Test
    fun analyze_failingDecoder_stillClosesTheFrame() {
        decodes = { error("native reader failed") }

        shouldThrow<IllegalStateException> { analyzer.analyze(frame()) }

        closed shouldBe 1
    }
}
