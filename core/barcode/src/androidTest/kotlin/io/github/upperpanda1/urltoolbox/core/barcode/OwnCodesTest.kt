package io.github.upperpanda1.urltoolbox.core.barcode

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.qr.QrPainter
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The scanner reads what the QR maker draws, in every look (ui-build-plan.md §7.4). */
@RunWith(AndroidJUnit4::class)
class OwnCodesTest {
    @Test
    fun everyLook_isReadByTheScanner() {
        val decoders = DecoderSettings.entries.associateWith { ZxingCppDecoder(it) }
        val wrong =
            buildList {
                for (text in TEXTS) {
                    for (look in QrLook.entries) {
                        for (square in SQUARES) {
                            val bitmap = picture(text, look, square)
                            for ((settings, decoder) in decoders) {
                                val found = decoder.decode(bitmap).map { it.text to it.format }
                                if (found != listOf(text to BarcodeFormat.QR_CODE)) {
                                    add("$look, $square pixels a square, $settings: \"$text\" read as $found")
                                }
                            }
                        }
                    }
                }
            }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    private fun picture(
        text: String,
        look: QrLook,
        square: Int,
    ): Bitmap {
        val picture = QrPainter.paint(requireNotNull(QrEncoder.encode(text)), look, square)
        return Bitmap.createBitmap(picture.argb, picture.side, picture.side, Bitmap.Config.ARGB_8888)
    }

    private companion object {
        val SQUARES = listOf(3, 5, 8, 16)
        val TEXTS =
            listOf(
                "https://www.example.org/spring-recipes/lemon",
                "বাংলা লেখা 🐛",
                "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Ada Lovelace\r\nTEL:+441234567890\r\nEND:VCARD\r\n",
            )
    }
}
