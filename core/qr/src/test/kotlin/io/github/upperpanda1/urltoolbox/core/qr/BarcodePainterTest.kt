package io.github.upperpanda1.urltoolbox.core.qr

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.assertions.withClue
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class BarcodePainterTest {
    private fun code(
        text: String,
        format: BarcodeFormat,
    ) = BarcodeEncoder.encode(text, format).shouldNotBeNull()

    /** 95 bars and an empty rim of 11 on both sides: 117. */
    private val ean = code("4006381333931", BarcodeFormat.EAN_13)

    @Test
    fun paint_bars_areWholePixels_asWideAsFits_withTheirRim() {
        val picture = BarcodePainter.paint(ean, width = 1_000, height = 2_000, thinnest = 3).shouldNotBeNull()
        picture.width shouldBe 117 * 8
        val row = picture.argb.take(picture.width)
        row.take(11 * 8).all { it == WHITE } shouldBe true
        row.takeLast(11 * 8).all { it == WHITE } shouldBe true
        // The first bar of an EAN is one wide, and so is the gap after it.
        row.subList(11 * 8, 12 * 8).all { it == BLACK } shouldBe true
        row.subList(12 * 8, 13 * 8).all { it == WHITE } shouldBe true
    }

    @Test
    fun paint_bars_areHighEnoughToAimAt_andNeverHigherThanTheRoom() {
        BarcodePainter.paint(ean, 1_000, 2_000, 3).shouldNotBeNull().height shouldBe 117 * 8 * 2 / 5
        BarcodePainter.paint(ean, 1_000, 200, 3).shouldNotBeNull().height shouldBe 200
    }

    /** 26 letters of Code 39 are 363 wide, and 385 with the rim. */
    @Test
    fun paint_barsTooThinAcross_runAlongTheLongSide() {
        val long = code(LONG, BarcodeFormat.CODE_39)
        val picture = BarcodePainter.paint(long, 1_000, 2_000, thinnest = 3).shouldNotBeNull()
        val bar = 2_000 / (long.width + 22)
        picture.height shouldBe (long.width + 22) * bar
        picture.width shouldBeLessThanOrEqual 1_000
        readPicture(picture) shouldBe (BarcodeFormat.CODE_39 to LONG)
        // Thick enough across, or no thicker the other way: they stay across, where people expect them.
        BarcodePainter.paint(long, 1_000, 2_000, thinnest = 2).shouldNotBeNull().width shouldBe (long.width + 22) * 2
        BarcodePainter.paint(long, 1_000, 1_000, thinnest = 3).shouldNotBeNull().width shouldBe (long.width + 22) * 2
    }

    @Test
    fun paint_squares_keepTheirShape_withTheirRim() {
        val code = code("hello", BarcodeFormat.DATA_MATRIX)
        val picture = BarcodePainter.paint(code, 700, 900, 3).shouldNotBeNull()
        val square = 700 / (code.width + 8)
        (picture.width to picture.height) shouldBe ((code.width + 8) * square to (code.height + 8) * square)
        picture.argb.take(picture.width * 4 * square).all { it == WHITE } shouldBe true
    }

    @Test
    fun paint_whatDoesntFit_isNoPicture() {
        BarcodePainter.paint(ean, 116, 116, 3).shouldBeNull()
        BarcodePainter.paint(ean, 117, 50, 3).shouldNotBeNull()
        BarcodePainter.paint(ean, 117, 0, 3).shouldBeNull()
        BarcodePainter.paint(code("hello", BarcodeFormat.AZTEC), 20, 500, 3).shouldBeNull()
    }

    @Test
    fun paint_everySizeOfWindow_canBeRead() {
        val codes =
            listOf(
                BarcodeFormat.EAN_13 to "4006381333931",
                BarcodeFormat.CODE_128 to "Member 0042",
                BarcodeFormat.PDF_417 to "PDF417 ticket 12",
                BarcodeFormat.AZTEC to "ticket 12",
            )
        for ((format, text) in codes) {
            for ((width, height) in listOf(720 to 900, 1_080 to 1_600, 1_440 to 600, 400 to 400)) {
                withClue("$format in $width x $height") {
                    readPicture(BarcodePainter.paint(code(text, format), width, height, 3).shouldNotBeNull()) shouldBe
                        (format to text)
                }
            }
        }
    }

    private companion object {
        const val LONG = "ABCDEFGHIJKLM1234567890-/."
        const val WHITE = 0xFFFFFFFF.toInt()
        const val BLACK = 0xFF000000.toInt()
    }
}
