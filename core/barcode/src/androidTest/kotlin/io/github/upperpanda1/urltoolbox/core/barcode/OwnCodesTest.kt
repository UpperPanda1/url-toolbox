package io.github.upperpanda1.urltoolbox.core.barcode

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.qr.BarcodeEncoder
import io.github.upperpanda1.urltoolbox.core.qr.BarcodePainter
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.qr.QrPainter
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The scanner reads what the app draws: QR codes in every look, and barcodes shown again (ui-build-plan.md §7.4, §15). */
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

    /** As it was scanned, so as it is saved: the same text of the same kind, also from bars along the long side. */
    @Test
    fun everyBarcodeShownAgain_isReadAsWhatItWas() {
        val decoders = DecoderSettings.entries.associateWith { ZxingCppDecoder(it) }
        val wrong =
            buildList {
                for ((format, text) in BARCODES) {
                    for ((width, height) in listOf(1_080 to 1_700, 720 to 900)) {
                        val code = requireNotNull(BarcodeEncoder.encode(text, format)) { "$format $text" }
                        val shown = requireNotNull(BarcodePainter.paint(code, width, height, thinnest = 3))
                        val bitmap =
                            Bitmap.createBitmap(shown.argb, shown.width, shown.height, Bitmap.Config.ARGB_8888)
                        for ((settings, decoder) in decoders) {
                            val found = decoder.decode(bitmap).map { it.format to it.text }
                            if (found != listOf(format to text)) {
                                add("$format in $width x $height, $settings: \"$text\" read as $found")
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
        val BARCODES =
            listOf(
                BarcodeFormat.EAN_13 to "4006381333931",
                BarcodeFormat.EAN_8 to "73513537",
                BarcodeFormat.UPC_A to "036000291452",
                BarcodeFormat.UPC_E to "01234505",
                BarcodeFormat.UPC_E to "01234531",
                BarcodeFormat.UPC_E to "01234543",
                BarcodeFormat.UPC_E to "12345670",
                BarcodeFormat.CODE_128 to "Member 0042",
                BarcodeFormat.CODE_39 to "ABCDEFGHIJKLM1234567890-/.",
                BarcodeFormat.CODE_93 to "hello 93",
                BarcodeFormat.CODABAR to "A40156B",
                BarcodeFormat.ITF to "00012345678905",
                BarcodeFormat.DATA_MATRIX to "M7b 2026",
                BarcodeFormat.AZTEC to "ticket 12",
                BarcodeFormat.PDF_417 to "M1LOVELACE/ADA        EABC123 DACLHRBG 0201 363Y012A0042 100",
            )
        val SQUARES = listOf(3, 5, 8, 16)
        val TEXTS =
            listOf(
                "https://www.example.org/spring-recipes/lemon",
                "বাংলা লেখা 🐛",
                "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Ada Lovelace\r\nTEL:+441234567890\r\nEND:VCARD\r\n",
            )
    }
}
