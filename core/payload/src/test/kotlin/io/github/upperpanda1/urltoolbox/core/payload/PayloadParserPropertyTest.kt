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
            "otpauth://totp/",
            "otpauth-migration://offline?data=",
            "LPA:1$",
            "BCD\n002\n1\nSCT\n",
            "SPC\n0200\n1\n",
            "upi://pay?pa=",
            "bitcoin:",
            "000201",
            "(01)09506000134352(",
            "M1DESMARAIS/LUC       E",
            "https://example.com/01/09506000134352/",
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
                val payload = PayloadParser.parseUnguarded(text, format)
                payload.headline()
                payload.textWithoutSecret(text)
                (payload as? Payload.Phone)?.serviceCode()
                (payload as? Payload.Link)?.onThePackage()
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
                "(10)" + "a".repeat(8_000),
                "(10)a".repeat(1_600),
                "(".repeat(PayloadParser.MAX_CHARS),
                "000201" + "0000".repeat(2_000),
                "BCD" + "\n".repeat(8_000),
                "otpauth://totp/a?" + "&".repeat(8_000),
                "LPA:1$" + "a.".repeat(4_000) + "$",
                "LPA:1$" + "a".repeat(8_000) + "$",
                "upi://pay?pa=a&" + "a=&".repeat(2_700),
                "tel:*21*1" + "*".repeat(8_000) + "%23",
                "tel:" + "*".repeat(8_000) + "%23",
                "https://example.com/01/09506000134352" + "/1".repeat(4_000),
            )
        for (text in inputs) {
            val nanos =
                measureNanoTime {
                    val payload = PayloadParser.parseUnguarded(text, BarcodeFormat.QR_CODE)
                    (payload as? Payload.Phone)?.serviceCode()
                    (payload as? Payload.Link)?.onThePackage()
                }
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
