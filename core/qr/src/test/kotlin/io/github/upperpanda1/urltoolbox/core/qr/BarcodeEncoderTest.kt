package io.github.upperpanda1.urltoolbox.core.qr

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.assertions.withClue
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** The other reader, ZXing's, says what a drawn barcode holds. The scanner's own reads them on an emulator. */
class BarcodeEncoderTest {
    @Test
    fun encode_everyKindWeCanDraw_readsBackAsWhatWasScanned() {
        for ((format, text) in SAMPLES) withClue("$format $text") { readBack(text, format) shouldBe (format to text) }
    }

    @Test
    fun encode_anyTextOfItsAlphabet_readsBackTheSame() =
        runBlocking<Unit> {
            val capitals = ('0'..'9') + ('A'..'Z') + "-. $/+%".toList()
            val ascii = (' '..'~').toList()
            val kinds =
                mapOf(
                    // Two: ZXing's reader wants more of a picture than one bar.
                    BarcodeFormat.CODE_128 to texts(ascii, 2..40),
                    BarcodeFormat.CODE_93 to texts(ascii, 2..30),
                    BarcodeFormat.CODE_39 to texts(capitals, 2..30),
                    BarcodeFormat.CODABAR to texts(('0'..'9') + "-$:/.+".toList(), 4..20).map { "A${it}B" },
                    BarcodeFormat.ITF to texts(('0'..'9').toList(), 3..12).map { it + it },
                    BarcodeFormat.DATA_MATRIX to texts(ascii, 1..200),
                    BarcodeFormat.AZTEC to texts(ascii, 1..200),
                    BarcodeFormat.PDF_417 to texts(ascii, 1..200),
                )
            for ((format, texts) in kinds) {
                var refused = 0
                checkAll(150, SAME_TEXTS, texts) { text ->
                    if (BarcodeEncoder.encode(text, format) == null) {
                        refused++
                        return@checkAll
                    }
                    withClue("$format \"$text\"") { readBack(text, format, only = format) shouldBe (format to text) }
                }
                // Texts that look like the reader's own words for something else are refused, and those are few.
                withClue("$format refused") { refused shouldBeLessThanOrEqual 15 }
            }
        }

    /** The reader's words for people, and for bytes: drawn from those, the code would say something else (plan, F2). */
    @Test
    fun encode_whatIsntWhatTheBarsSaid_isRefused() {
        val texts =
            listOf(
                "(01)09521234543213(10)ABC",
                "(8008)2512312359",
                "[)>\u241E06\u241D1P123",
                "<NUL><SOH>",
                "a<GS>b",
                "x<U+80>",
                "x<U+20AC>y",
                "Gr\u00FC\u00DFe",
                "\u00F1\u0031\u0032",
                "a\u001Db",
                "\uFFFD",
            )
        for (text in texts) {
            for (format in listOf(
                BarcodeFormat.CODE_128,
                BarcodeFormat.DATA_MATRIX,
                BarcodeFormat.AZTEC,
                BarcodeFormat.PDF_417,
            )) {
                withClue("$format $text") { BarcodeEncoder.encode(text, format).shouldBeNull() }
            }
        }
    }

    @Test
    fun encode_whatOnlyLooksLikeIt_isDrawn() {
        for (text in listOf("(1) red", "(a)", "a (01) b", "<b>bold</b>", "a<b", "x <3 y", "tab\tand\nline")) {
            withClue(text) { readBack(text, BarcodeFormat.DATA_MATRIX) shouldBe (BarcodeFormat.DATA_MATRIX to text) }
        }
    }

    /** "A" and nine digits is how the reader writes a Code 32 (Italian medicines), whose bars hold six letters. */
    @Test
    fun encode_code32_isRefused() {
        BarcodeEncoder.encode("A012345676", BarcodeFormat.CODE_39).shouldBeNull()
        BarcodeEncoder.encode("A01234567", BarcodeFormat.CODE_39).shouldNotBeNull()
        BarcodeEncoder.encode("B012345676", BarcodeFormat.CODE_39).shouldNotBeNull()
    }

    @Test
    fun encode_whatTheKindCantHold_isRefused() {
        val wrong =
            listOf(
                BarcodeFormat.EAN_13 to "4006381333932",
                BarcodeFormat.EAN_13 to "400638133393",
                BarcodeFormat.EAN_8 to "73513538",
                BarcodeFormat.UPC_A to "036000291453",
                BarcodeFormat.UPC_E to "01234566",
                BarcodeFormat.UPC_E to "0012345000065",
                BarcodeFormat.ITF to "123",
                BarcodeFormat.ITF to "12a4",
                BarcodeFormat.CODABAR to "A12x4B",
                BarcodeFormat.CODE_128 to "",
            )
        for ((format, text) in wrong) withClue("$format $text") { BarcodeEncoder.encode(text, format).shouldBeNull() }
    }

    /** An EAN without its last digit is one the library would complete: the bars would say more than was scanned. */
    @Test
    fun encode_neverAddsAnything() {
        BarcodeEncoder.encode("400638133393", BarcodeFormat.EAN_13).shouldBeNull()
        BarcodeEncoder.encode("7351353", BarcodeFormat.EAN_8).shouldBeNull()
        BarcodeEncoder.encode("03600029145", BarcodeFormat.UPC_A).shouldBeNull()
        BarcodeEncoder.encode("0123456", BarcodeFormat.UPC_E).shouldBeNull()
        BarcodeEncoder.encode("12345", BarcodeFormat.CODABAR).shouldBeNull()
    }

    @Test
    fun encode_kindsWithoutAWriter_areRefused() {
        val drawn = SAMPLES.map { it.first }.toSet()
        for (format in BarcodeFormat.entries - drawn) {
            withClue(format) { BarcodeEncoder.encode("01234565", format).shouldBeNull() }
        }
    }

    @Test
    fun encode_longerThanAPhoneCanShow_isRefused() {
        BarcodeEncoder.encode("a".repeat(54), BarcodeFormat.CODE_128).shouldNotBeNull().width shouldBeLessThanOrEqual
            638
        BarcodeEncoder.encode("a".repeat(55), BarcodeFormat.CODE_128).shouldBeNull()
        // Two digits in the room of one letter.
        BarcodeEncoder.encode("1".repeat(80), BarcodeFormat.CODE_128).shouldNotBeNull()
        BarcodeEncoder.encode("1".repeat(82), BarcodeFormat.CODE_128).shouldBeNull()
        BarcodeEncoder.encode("a".repeat(500), BarcodeFormat.AZTEC).shouldNotBeNull()
        BarcodeEncoder.encode("a".repeat(501), BarcodeFormat.AZTEC).shouldBeNull()
    }

    @Test
    fun encode_barsAreOneRow() {
        val bars = BarcodeEncoder.encode("4006381333931", BarcodeFormat.EAN_13).shouldNotBeNull()
        (bars.width to bars.height) shouldBe (95 to 1)
        bars.isLinear shouldBe true
        BarcodeEncoder.encode("hello", BarcodeFormat.DATA_MATRIX).shouldNotBeNull().isLinear shouldBe false
    }

    private fun texts(
        letters: List<Char>,
        length: IntRange,
    ) = Arb.string(length, Arb.element(letters).map { Codepoint(it.code) })

    private companion object {
        /**
         * The same texts every time: in some of thousands of pictures ZXing's reader finds nothing, a Data Matrix of
         * "QQ" for one, which the scanner's own reader reads [measured]. No reason for a build to fail by chance.
         */
        val SAME_TEXTS = PropTestConfig(seed = 20_261_229)
        val SAMPLES =
            listOf(
                BarcodeFormat.EAN_13 to "4006381333931",
                BarcodeFormat.EAN_8 to "73513537",
                BarcodeFormat.UPC_A to "036000291452",
                BarcodeFormat.UPC_E to "01234565",
                BarcodeFormat.CODE_128 to "Member 0042",
                BarcodeFormat.CODE_128 to "9876543210",
                BarcodeFormat.CODE_39 to "ABC-123",
                BarcodeFormat.CODE_93 to "hello 93",
                BarcodeFormat.CODABAR to "A40156B",
                BarcodeFormat.ITF to "00012345678905",
                BarcodeFormat.DATA_MATRIX to "M7b 2026",
                BarcodeFormat.AZTEC to "ticket 12",
                BarcodeFormat.PDF_417 to "M1LOVELACE/ADA        EABC123 DACLHRBG 0201 363Y012A0042 100",
            )
    }
}
