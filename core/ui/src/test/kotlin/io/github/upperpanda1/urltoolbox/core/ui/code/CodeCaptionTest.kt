package io.github.upperpanda1.urltoolbox.core.ui.code

import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.Test

class CodeCaptionTest {
    private fun caption(text: String) = PayloadParser.parse(text).caption("Kind")

    @Test
    fun caption_ofALinkOrText_isWhatTheCodeSays() {
        caption("https://www.example.org/lemon") shouldBe "https://www.example.org/lemon"
        caption("Table 12\norder at the bar") shouldBe "Table 12"
    }

    @Test
    fun caption_ofAnythingElse_namesItsKind() {
        caption("tel:+431234567") shouldBe "Kind \u00B7 +431234567"
        caption("BEGIN:VCARD\nVERSION:3.0\nFN:Ada Lovelace\nEND:VCARD") shouldBe "Kind \u00B7 Ada Lovelace"
        caption("BEGIN:VEVENT\nDTSTART:20270101T200000Z\nEND:VEVENT") shouldBe "Kind"
    }

    /** It is on screen, in the share sheet, and read aloud. */
    @Test
    fun caption_neverHasThePassword() {
        val caption = caption("WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;")

        caption shouldBe "Kind \u00B7 Cafe Pixel"
        caption shouldNotContain "lemon"
    }

    /** A turned-around address can't pass for another one, as everywhere else in the app. */
    @Test
    fun caption_showsHiddenCharacters() {
        caption("mailto:one%E2%80%AE@bank.com") shouldBe "Kind \u00B7 oneU+202E@bank.com"
        Payload.Text("a\u202Eb").caption("Kind") shouldBe "aU+202Eb"
    }

    @Test
    fun caption_ofALongText_isShort() {
        caption("x".repeat(100)) shouldBe "x".repeat(100)
        caption("x".repeat(2_000)) shouldBe "x".repeat(99) + "\u2026"
        caption("\uD83D\uDC1B".repeat(99)) shouldBe "\uD83D\uDC1B".repeat(49) + "\u2026"
    }
}
