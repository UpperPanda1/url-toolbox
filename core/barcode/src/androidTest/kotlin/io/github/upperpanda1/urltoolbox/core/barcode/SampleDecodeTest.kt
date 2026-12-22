package io.github.upperpanda1.urltoolbox.core.barcode

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Decodes the committed sample pictures (scripts/gen_barcode_samples.py) with the real native reader.
 * Runs on an emulator in CI (.github/workflows/emulator.yml): the JVM tests can't load zxing-cpp.
 */
@RunWith(AndroidJUnit4::class)
class SampleDecodeTest {
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    private val expected: Map<String, Set<Pair<String, BarcodeFormat>>> =
        assets
            .open("samples/manifest.tsv")
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t', limit = 3) }
            .groupBy({ it[0] }, { unescape(it[2]) to BarcodeFormat.valueOf(it[1]) })
            .mapValues { it.value.toSet() }

    @Test
    fun imageSettings_readEverySample() {
        val decoder = ZxingCppDecoder(DecoderSettings.IMAGE)
        assertTrue("manifest lists samples", expected.size >= 10)
        assertNoMismatch(decoder, expected)
    }

    @Test
    fun cameraSettings_readEverySingleCodeSample() {
        assertNoMismatch(ZxingCppDecoder(DecoderSettings.CAMERA), expected.filterValues { it.size == 1 })
    }

    /** Checks every file before failing, so one emulator run lists every sample that went wrong. */
    private fun assertNoMismatch(
        decoder: BarcodeDecoder,
        samples: Map<String, Set<Pair<String, BarcodeFormat>>>,
    ) {
        val wrong =
            samples.mapNotNull { (file, codes) ->
                val found = decodeFile(decoder, file)
                if (found == codes) null else "$file: expected ${codes.show()}, found ${found.show()}"
            }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    private fun Set<Pair<String, BarcodeFormat>>.show() =
        joinToString(
            prefix = "[",
            postfix = "]",
        ) { (text, format) -> "$format \"${text.replace("\r", "\\r").replace("\n", "\\n")}\"" }

    @Test
    fun cameraSettings_stopAtOneCode() {
        val decoder = ZxingCppDecoder(DecoderSettings.CAMERA)
        val file = expected.filterValues { it.size > 1 }.keys.first()
        assertEquals(1, decodeFile(decoder, file).size)
    }

    @Test
    fun textSamples_areNotBinary() {
        val decoder = ZxingCppDecoder(DecoderSettings.IMAGE)
        val binary = expected.keys.filter { file -> decoder.decode(bitmap(file)).any { it.isBinary } }
        assertEquals(binary.joinToString(), 0, binary.size)
    }

    private fun decodeFile(
        decoder: BarcodeDecoder,
        file: String,
    ): Set<Pair<String, BarcodeFormat>> = decoder.decode(bitmap(file)).map { it.text to it.format }.toSet()

    private fun bitmap(file: String) =
        assets.open("samples/$file").use { stream ->
            requireNotNull(BitmapFactory.decodeStream(stream)) { "can't read $file" }
        }

    private fun unescape(text: String): String =
        buildString {
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c == '\\' && i + 1 < text.length) {
                    append(
                        when (text[i + 1]) {
                            'n' -> '\n'
                            'r' -> '\r'
                            't' -> '\t'
                            else -> text[i + 1]
                        },
                    )
                    i += 2
                } else {
                    append(c)
                    i++
                }
            }
        }
}
