package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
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
}
