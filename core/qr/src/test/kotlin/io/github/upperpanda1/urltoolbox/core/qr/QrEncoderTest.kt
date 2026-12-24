package io.github.upperpanda1.urltoolbox.core.qr

import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadWriter
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test

class QrEncoderTest {
    private fun code(text: String) = QrEncoder.encode(text).shouldNotBeNull()

    /** ZXing's own default turns every one of these but the first two into question marks, without an error. */
    @Test
    fun encode_anyAlphabet_readsBackTheSame() {
        val texts =
            listOf(
                "https://example.org",
                "Grüße aus Köln",
                "বাংলা লেখা",
                "日本語のテキスト",
                "العربية",
                "Ω≈ç√ mixed",
                "emoji 🐛🔗",
                "WIFI:S:Café Pixel;T:WPA;P:pässwörd;;",
            )
        for (text in texts) withClue(text) { code(text).read().text shouldBe text }
    }

    @Test
    fun encode_whatTheAppWrites_readsBackTheSame() {
        val payloads =
            listOf(
                Payload.Wifi("Cafe; Pixel", "lemon:\"tart\"", WifiSecurity.WPA, hidden = true),
                Payload.Contact("Ada Lovelace", "Lovelace", "Ada", phones = listOf("+44 1"), note = "a\nb"),
                Payload.Email(listOf("ada@example.org"), subject = "Hi & bye", body = "one\ntwo"),
                Payload.Geo(48.8584, 2.2945),
            )
        for (payload in payloads) {
            val text = PayloadWriter.write(payload)
            withClue(text) { code(text).read().text shouldBe text }
        }
    }

    @Test
    fun encode_anyText_readsBackOrIsRefused() =
        runBlocking<Unit> {
            val letters = Arb.int(0x20..0x1FFFF).filter { it !in 0xD800..0xDFFF }.map { Codepoint(it) }
            val texts = Arb.list(letters, 1..500).map { list -> list.joinToString("") { Character.toString(it.value) } }
            checkAll(300, texts) { text ->
                val code = QrEncoder.encode(text)
                if (code == null) {
                    (text.toByteArray().size > 2_300) shouldBe true
                } else {
                    code.read().text shouldBe text
                }
            }
        }

    /** Some scanners stumble over the marker that names the alphabet, so plain text goes without it. */
    @Test
    fun encode_plainText_hasNoAlphabetMarker() {
        // ISO/IEC 18004: "]Q1" is a plain code, "]Q2" one that names its alphabet.
        code("https://example.org/~a?b=c").read().symbologyModifier shouldBe 1
        code("é").read().symbologyModifier shouldBe 2
    }

    @Test
    fun encode_fillsACodeToTheLastByte_andRefusesOneMore() {
        code("a".repeat(2_331)).size shouldBe 177
        QrEncoder.encode("a".repeat(2_332)).shouldBeNull()
        QrEncoder.encode("ä".repeat(1_200)).shouldBeNull()
    }

    @Test
    fun encode_nothing_isNoCode() = QrEncoder.encode("").shouldBeNull()

    /** Level M, the usual one: 14 letters fit the smallest code, at level Q only 11 would. */
    @Test
    fun encode_usesTheUsualErrorCorrection() {
        code("a".repeat(14)).size shouldBe 21
        code("a".repeat(15)).size shouldBe 25
    }

    @Test
    fun inCorner_isTheThreeBigSquares() {
        val code = code("a")
        val corners = (0 until 21).sumOf { y -> (0 until 21).count { x -> code.inCorner(x, y) } }
        corners shouldBe 3 * 7 * 7
        for ((x, y) in listOf(0 to 0, 6 to 6, 14 to 0, 20 to 6, 0 to 14, 6 to 20)) {
            withClue("$x, $y") { code.inCorner(x, y) shouldBe true }
        }
        for ((x, y) in listOf(7 to 0, 0 to 7, 13 to 0, 0 to 13, 14 to 14, 20 to 20, 14 to 7)) {
            withClue("$x, $y") { code.inCorner(x, y) shouldBe false }
        }
    }
}
