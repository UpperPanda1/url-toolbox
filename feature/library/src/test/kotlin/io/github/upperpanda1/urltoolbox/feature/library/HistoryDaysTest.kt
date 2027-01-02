package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HistoryDaysTest {
    private val vienna = ZoneId.of("Europe/Vienna")
    private val now = Instant.parse("2026-12-23T09:00:00Z")

    private fun title(
        content: String,
        type: ContentType,
        cleanedUrl: String? = null,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ) = historyDays(listOf(item(content, type, now, cleanedUrl).copy(format = format)), now, vienna)
        .single()
        .rows
        .single()
        .title

    /** 23:30 UTC on the 22nd is already the 23rd in Vienna. */
    @Test
    fun days_areTheReadersOwn() {
        val items =
            listOf(
                item("a", at = Instant.parse("2026-12-23T08:00:00Z")),
                item("b", at = Instant.parse("2026-12-22T23:30:00Z")),
                item("c", at = Instant.parse("2026-12-22T22:30:00Z")),
                item("d", at = Instant.parse("2026-12-01T12:00:00Z")),
            )

        val days = historyDays(items, now, vienna)

        days.map { it.name } shouldBe listOf(DayName.Today, DayName.Yesterday, DayName.Date)
        days.map { day -> day.rows.map { it.item.content } } shouldBe listOf(listOf("a", "b"), listOf("c"), listOf("d"))
        days.last().date shouldBe LocalDate.parse("2026-12-01")
    }

    @Test
    fun title_ofALink_isTheSiteItLeadsTo() {
        title("https://www.example.org/a?b=c", ContentType.URL, "https://www.example.org/a") shouldBe "www.example.org"
        title(
            "https://l.facebook.com/l.php?u=https%3A%2F%2Fexample.org%2F",
            ContentType.URL,
            "https://example.org/",
        ) shouldBe "example.org"
        // Cyrillic letters that look like apple.com are shown as they are written.
        title("https://\u0430\u0440\u0440\u04CF\u0435.com/", ContentType.URL) shouldBe "xn--80ak6aa92e.com"
    }

    private fun row(item: SavedItem) = historyDays(listOf(item), now, vienna).single().rows.single()

    /** Whatever a link is called, where it goes stays in sight (ui-build-plan.md §9.3). */
    @Test
    fun aLabelledLink_stillShowsItsSite() {
        val bank = item("https://bank.example.net/login", ContentType.URL, now, "https://bank.example.net/login")

        row(bank).let { listOf(it.title, it.named, it.says) } shouldBe listOf("bank.example.net", false, null)
        row(bank.copy(title = "My bank")).let { listOf(it.title, it.named, it.says) } shouldBe
            listOf("My bank", true, "bank.example.net")
    }

    @Test
    fun aLabelledShortLink_showsItself_andWhereItGoes() {
        val row = row(shortLink(at = now).copy(title = "Menu"))

        listOf(row.title, row.says, row.goesTo) shouldBe listOf("Menu", "spoo.me/x7Kq2a", "www.example.org")
    }

    @Test
    fun aLabel_showsHiddenCharacters() {
        row(item("x", at = now).copy(title = "a\u202Eb")).title shouldBe "aU+202Eb"
    }

    @Test
    fun title_ofWifi_isTheNetwork_neverThePassword() {
        title("WIFI:S:Cafe;T:WPA;P:secret-word;;", ContentType.WIFI) shouldBe "Cafe"
    }

    @Test
    fun title_ofAProduct_needsItsFormat() {
        title("4006381333931", ContentType.PRODUCT, format = BarcodeFormat.EAN_13) shouldBe "4006381333931"
    }

    /** Every one of them is on the same few sites, so the site alone would name them all alike. */
    @Test
    fun title_ofAShortLink_isTheWholeShortLink_withWhereItGoes() {
        val row = historyDays(listOf(shortLink(at = now)), now, vienna).single().rows.single()

        row.title shouldBe "spoo.me/x7Kq2a"
        row.goesTo shouldBe "www.example.org"
    }

    /** A short link that was scanned is somebody else's: nobody told us where it goes. */
    @Test
    fun title_ofAScannedShortLink_isItsSite() {
        val scanned = item("https://spoo.me/x7Kq2a", ContentType.URL, now, "https://spoo.me/x7Kq2a")
        val row = historyDays(listOf(scanned), now, vienna).single().rows.single()

        row.title shouldBe "spoo.me"
        row.goesTo shouldBe null
    }

    /** What a code is goes by its text: items saved before the app knew the kind get it right, too (M7d plan, D2). */
    @Test
    fun aLoginKey_isNamedByWhoItIsFor_alsoWhenItWasSavedAsAText() {
        val row = row(item("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP", ContentType.TEXT, now))
        row.title shouldBe "Example \u00B7 alice"
        row.type shouldBe ContentType.LOGIN_KEY
        row(item("otpauth-migration://offline?data=abc", ContentType.TEXT, now)).title shouldBe null
        row(shortLink(at = now)).type shouldBe ContentType.URL
        // A number that lost its kind of barcode on the way is still the product it was saved as.
        row(item("4006381333931", ContentType.PRODUCT, now).copy(format = null)).type shouldBe ContentType.PRODUCT
    }
}
