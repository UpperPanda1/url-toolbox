package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

class WhyFoundTest {
    private val now = Instant.EPOCH
    private val wifi = item("WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;", ContentType.WIFI)
    private val link = item("https://www.example.org/spring-recipes/lemon", ContentType.URL).cleaned()

    private fun SavedItem.cleaned() = copy(cleanedUrl = content)

    /** Null when the item is left out. */
    private fun why(
        item: SavedItem,
        typed: String,
    ): WhyFound? =
        historyDays(listOf(item), now, ZoneOffset.UTC, typed)
            .flatMap { it.rows }
            .singleOrNull()
            ?.why

    @Test
    fun aWifiPassword_isNeverWhatWasFound() {
        why(wifi, "lemon") shouldBe null
        why(wifi, "lemon-tart") shouldBe null
        why(wifi, "TART") shouldBe null
        // Half of the search can't come from the password either.
        why(wifi, "cafe lemon") shouldBe null
        why(wifi.copy(content = "WIFI:T:nopass;S:Cafe;P:lemon;;"), "lemon") shouldBe null
        why(wifi.copy(content = "WIFI:P:a\\;lemon;S:Cafe;T:WPA;;"), "lemon") shouldBe null
        why(wifi.copy(content = "WIFI:S:Cafe;T:WPA;P:\"lemon\";;"), "lemon") shouldBe null
        // Keys written in odd ways that readers still take for the password.
        why(wifi.copy(content = "WIFI:S:Cafe;T:WPA;P :lemon;;"), "lemon") shouldBe null
        why(wifi.copy(content = "WIFI:S:Cafe;T:WPA;\\P:lemon;;"), "lemon") shouldBe null
        // Found by its kind, although the password has the same word: the password is no reason to show.
        why(wifi.copy(content = "WIFI:S:Cafe;T:WPA;P:wifi 123;;"), "wifi") shouldBe WhyFound.Unclear
        // A password that begins like the name of its kind of security.
        why(wifi.copy(content = "WIFI:S:Cafe;T:WPA;P:wpa2secret;;"), "wpa2") shouldBe null
    }

    @Test
    fun aWifiNetwork_isFoundByEverythingElse() {
        why(wifi, "pix caf") shouldBe WhyFound.Shown
        why(wifi, "wifi") shouldBe WhyFound.Unclear
        why(wifi.copy(content = "WIFI:S:lemon;T:WPA;P:lemon;;"), "lemon") shouldBe WhyFound.Shown
        why(wifi.copy(title = "Lemon tree"), "lemon") shouldBe WhyFound.Shown
        why(wifi.copy(tags = listOf(Tag(1, "lemonade"))), "lemon") shouldBe WhyFound.InTag("lemonade")
        why(wifi.copy(folder = Folder(1, "Lemons")), "lemon") shouldBe WhyFound.InFolder("Lemons")
    }

    @Test
    fun theRestOfALink_isShown_whenTheRowShowsOnlyItsSite() {
        why(link, "example") shouldBe WhyFound.Shown
        why(link, "lemon") shouldBe WhyFound.Text("/spring-recipes/lemon")
        why(link, "org lemon") shouldBe WhyFound.Text("/spring-recipes/lemon")
        why(shortLink(longUrl = "https://www.example.org/lemon"), "lemon") shouldBe WhyFound.Text("/lemon")
        why(shortLink(), "spoo") shouldBe WhyFound.Shown
    }

    /** The row cuts off the end of a long line, so the line starts near what was found. */
    @Test
    fun whatIsFarIntoALongLine_isStillInSight() {
        val long = item("https://example.org/a-very-long-way/through/many/folders/lemon?x=1", ContentType.URL).cleaned()
        why(long, "lemon") shouldBe WhyFound.Text("\u2026/lemon?x=1")
        val text = item("The first line is the title\nand somewhere down here is a lemon, yellow")
        why(text, "lemon") shouldBe WhyFound.Text("\u2026lemon, yellow")
    }

    @Test
    fun aLineOfTheCard_isShown() {
        val card =
            item("BEGIN:VCARD\nVERSION:3.0\nN:Lima;Ana\nFN:Ana Lima\nORG:Lemon Bakery\nEND:VCARD", ContentType.CONTACT)
        why(card, "ana") shouldBe WhyFound.Shown
        why(card, "bakery") shouldBe WhyFound.Text("Lemon Bakery")
        why(card, "vcard") shouldBe WhyFound.Unclear
    }

    @Test
    fun capitalsAccentsAndOtherAlphabets_areComparedAsTheIndexDoes() {
        why(item("Cafe\u0301 Gru\u00DFe\nx"), "CAFÉ") shouldBe WhyFound.Shown
        why(item("বাংলা ভাষা"), "বাংলা") shouldBe WhyFound.Shown
        why(item("x").copy(tags = listOf(Tag(1, "100%"))), "100%") shouldBe WhyFound.InTag("100%")
        why(item("x").copy(tags = listOf(Tag(1, "🎉 party"))), "🎉") shouldBe WhyFound.InTag("🎉 party")
    }

    @Test
    fun withoutASearch_nothingIsExplainedOrLeftOut() {
        why(wifi, "") shouldBe WhyFound.Shown
        why(wifi, "  ") shouldBe WhyFound.Shown
    }

    /** Whatever is typed, and however the code is written: no line ever holds the password. */
    @Test
    fun noReason_everHoldsAPassword() =
        runBlocking<Unit> {
            val parts =
                listOf(
                    "S:Cafe",
                    "T:WPA",
                    "P:Zitrone7",
                    "H:true",
                    "p:Zitrone7",
                    "P :Zitrone7",
                    "\\P:Zitrone7",
                    "P:\"Zitrone7\"",
                    "I:me",
                    "X:\\;P",
                )
            checkAll(
                500,
                Arb.list(Arb.element(parts), 1..6),
                Arb.element("zit", "Zitrone7", "wpa zit", "cafe"),
            ) { fields, typed ->
                // Without a name it isn't a Wi-Fi code to the app, but any text.
                val code = (fields + "S:Cafe").shuffled(Random(fields.size)).joinToString(";", "WIFI:", ";;")
                val found = why(item(code, ContentType.WIFI), typed)
                (found.toString().contains("Zitrone", ignoreCase = true)) shouldBe false
                if (typed != "cafe") found shouldBe null
            }
        }

    /** Also one that an older version of the app saved as a text. */
    @Test
    fun aLoginKeyOrEsim_isNeverFoundByItsSecret() {
        for (type in listOf(ContentType.LOGIN_KEY, ContentType.TEXT)) {
            val key = item("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP", type)
            why(key, "jbsw") shouldBe null
            why(key, "JBSWY3DPEHPK3PXP") shouldBe null
            why(key, "example jbsw") shouldBe null
            why(key, "alice") shouldBe WhyFound.Shown
            why(key.copy(title = "My login"), "exam") shouldBe WhyFound.Shown
        }
        val all = item("otpauth-migration://offline?data=CjEKCkhlbGxv", ContentType.LOGIN_KEY)
        why(all, "cjek") shouldBe null
        val esim = item("LPA:1\$rsp.example.com\$JQ-209U6H", ContentType.ESIM)
        why(esim, "209u6h") shouldBe null
        why(esim, "rsp") shouldBe WhyFound.Shown
    }

    @Test
    fun aPayment_isFoundByItsAccountAndReference() {
        val bill =
            item(
                "BCD\n002\n1\nSCT\n\nFranz Mustermann\nDE71110220330123456789\nEUR12.3\n\n\nInvoice 2026-114",
                ContentType.PAYMENT,
            )
        why(bill, "mustermann") shouldBe WhyFound.Shown
        why(bill, "invoice") shouldBe WhyFound.Text("Invoice 2026-114")
    }
}
