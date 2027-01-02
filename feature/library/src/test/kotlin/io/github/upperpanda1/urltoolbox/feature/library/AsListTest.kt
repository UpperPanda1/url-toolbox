package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.Test
import java.time.Instant

/** Selected items as one text, a line for each (M7f plan, D4 and D5). */
class AsListTest {
    private fun code(
        content: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ) = item(content, ContentType.TEXT, Instant.EPOCH).copy(format = format)

    private fun asList(items: List<SavedItem>) = asList(items) { "a ${it.name}" }

    private fun line(item: SavedItem) = asList(listOf(item))

    @Test
    fun aListOfBooks_isTheirNumbers_inTheOrderOnTheScreen() {
        asList(listOf("9783161484100", "4006381333931").map { code(it, BarcodeFormat.EAN_13) }) shouldBe
            "9783161484100\n4006381333931"
    }

    @Test
    fun links_areWhole_andScannedOnesWithoutTheirTrackers() {
        val scanned = "https://example.org/a?utm_source=x"
        line(code(scanned).copy(contentType = ContentType.URL, cleanedUrl = "https://example.org/a")) shouldBe
            "https://example.org/a"
        // What was kept or made is what the person chose, tracking parts and all.
        line(code(scanned).copy(kind = ItemKind.LINK)) shouldBe scanned
        line(shortLink(at = Instant.EPOCH)) shouldBe "https://spoo.me/x7Kq2a"
    }

    @Test
    fun aText_isOneLine() {
        line(code("two\r\nlines \n\n and a\ttab ")) shouldBe "two lines and a tab"
        // With a link in it, it is still the text.
        line(code("Menu: https://example.org/m?utm_source=x").copy(cleanedUrl = "https://example.org/m")) shouldBe
            "Menu: https://example.org/m?utm_source=x"
    }

    @Test
    fun anythingElse_isWhatItsCardSays() {
        line(code("MECARD:N:Lovelace,Ada;TEL:123;TEL:456;;")) shouldBe "Ada Lovelace, 123, 456"
        line(code("tel:+431234")) shouldBe "+431234"
        line(code("geo:48.8584,2.2945?q=Tower")) shouldBe "Tower, 48.8584, 2.2945"
    }

    @Test
    fun passwordsAndKeys_areNeverInIt() {
        val secrets =
            listOf(
                "WIFI:S:Cafe;T:WPA;P:secret-word;;" to "Cafe",
                "otpauth://totp/Example:alice?secret=SECRET2WORD" to "Example, alice",
                "LPA:1\$rsp.example.com\$SECRET-CODE" to "rsp.example.com",
            )
        for ((text, shown) in secrets) withClue(text) { line(code(text)) shouldBe shown }
        // Nothing in it can be told, so its name stands there, or what it is.
        val export = code("otpauth-migration://offline?data=SECRET")
        asList(listOf(code("one"), export, code("two"))) shouldBe "one\na LOGIN_KEY\ntwo"
        line(export.copy(title = "Old phone")) shouldBe "Old phone"
        asList(secrets.map { code(it.first) }).lowercase() shouldNotContain "secret"
    }
}
