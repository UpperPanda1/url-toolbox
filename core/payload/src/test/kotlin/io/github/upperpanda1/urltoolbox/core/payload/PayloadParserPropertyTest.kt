package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.system.measureNanoTime

class PayloadParserPropertyTest {
    private val prefixes =
        listOf(
            "WIFI:",
            "MECARD:",
            "BIZCARD:",
            "BEGIN:VCARD\n",
            "BEGIN:VEVENT\n",
            "BEGIN:VCALENDAR\nBEGIN:VEVENT\n",
            "MATMSG:",
            "mailto:",
            "tel:",
            "sms:",
            "SMSTO:",
            "mms:",
            "geo:",
            "URLTO:",
            "MEBKM:",
            "https://",
        )

    /** Characters that mean something to one of the readers, so random text hits the edge cases. */
    private val specials = "\\;:,\"=?&%+-.\r\n\t TZ0123456789abcABC=é"

    private val hostile =
        Arb.choice(
            Arb.string(0..200),
            Arb.list(Arb.element(specials.toList()), 0..300).map { it.joinToString("") },
            Arb
                .list(Arb.element(specials.toList()), 0..200)
                .map { it.joinToString("") }
                .map { body -> prefixes.random() + body },
            Arb.list(Arb.element(listOf("TEL:", "N:", "\\", ";", "DTSTART:2025", "%C3", "=", ":")), 0..100).map {
                prefixes.random() + it.joinToString("")
            },
        )

    @Test
    fun parse_neverThrows_evenWithoutTheSafetyNet() {
        runBlocking {
            checkAll(5_000, hostile, Arb.enum<BarcodeFormat>()) { text, format ->
                PayloadParser.parseUnguarded(text, format)
            }
        }
    }

    @Test
    fun parse_productFormats_neverThrowOnDigits() {
        runBlocking {
            val digits = Arb.int(0..20).map { n -> (1..n).joinToString("") { (0..9).random().toString() } }
            checkAll(2_000, digits, Arb.element(BarcodeFormat.entries.filter { it.isProductCode })) { code, format ->
                PayloadParser.parseUnguarded(code, format)
            }
        }
    }

    @Test
    fun parse_worstCaseInput_isFast() {
        val inputs =
            listOf(
                "WIFI:" + "\\".repeat(PayloadParser.MAX_CHARS - 5),
                "BEGIN:VCARD\n" + " x\n".repeat(2_000),
                "BEGIN:VCARD\nNOTE;ENCODING=QUOTED-PRINTABLE:" + "=\n".repeat(3_000),
                "mailto:" + "&".repeat(PayloadParser.MAX_CHARS - 7),
                "geo:" + "1,".repeat(4_000),
                "MECARD:" + "TEL:1;".repeat(1_300),
                "WIFI:" + ";".repeat(PayloadParser.MAX_CHARS - 5),
                "MECARD:" + "a;".repeat(4_000),
            )
        for (text in inputs) {
            val nanos = measureNanoTime { PayloadParser.parseUnguarded(text, BarcodeFormat.QR_CODE) }
            (nanos / 1_000_000) shouldBeLessThan 500L
        }
    }

    @Test
    fun parse_numberTooLargeForADouble_isNotALocation_andDoesNotThrow() {
        val huge = "9".repeat(400)
        for (text in listOf("geo:0,0,$huge", "geo:$huge,0", "geo:0,$huge")) {
            PayloadParser.parseUnguarded(text, BarcodeFormat.QR_CODE) shouldBe Payload.Text(text)
        }
    }
}
