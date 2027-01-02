package io.github.upperpanda1.urltoolbox.core.ui.result

import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class EventTimesTest {
    private val vienna = ZoneId.of("Europe/Vienna")
    private val evening = LocalDateTime.parse("2027-01-01T20:00:00")

    // Java's CLDR puts a narrow no-break space before PM.
    private fun EventTime.text() = asText(vienna, Locale.US).replace('\u202F', ' ')

    private fun EventTime.instant() = Instant.ofEpochMilli(toMillis(vienna)).toString()

    @Test
    fun asText_isTheReadersOwnTime() {
        EventTime.Floating(evening).text() shouldBe "Jan 1, 2027, 8:00 PM"
        EventTime.Utc(evening).text() shouldBe "Jan 1, 2027, 9:00 PM"
        EventTime.InZone(evening, "Asia/Tokyo").text() shouldBe "Jan 1, 2027, 12:00 PM"
        EventTime.Day(LocalDate.parse("2027-01-01")).text() shouldBe "Jan 1, 2027"
    }

    @Test
    fun asText_unknownZone_keepsTheClockTimeAndNamesIt() {
        EventTime.InZone(evening, "W. Moon Standard Time").text() shouldBe
            "Jan 1, 2027, 8:00 PM (W. Moon Standard Time)"
    }

    @Test
    fun toMillis_isTheSameMoment() {
        EventTime.Floating(evening).instant() shouldBe "2027-01-01T19:00:00Z"
        EventTime.Utc(evening).instant() shouldBe "2027-01-01T20:00:00Z"
        EventTime.InZone(evening, "Asia/Tokyo").instant() shouldBe "2027-01-01T11:00:00Z"
        EventTime.InZone(evening, "nonsense").instant() shouldBe "2027-01-01T19:00:00Z"
        // Calendars read all-day dates in UTC, wherever the phone is.
        EventTime.Day(LocalDate.parse("2027-01-01")).instant() shouldBe "2027-01-01T00:00:00Z"
    }

    /** A boarding pass has no year, so none is shown that we only worked out. */
    @Test
    fun dayAndMonth_leavesTheYearOut_inEveryOrder() {
        val day = LocalDate.of(2026, 11, 22)
        mapOf(
            "en-US" to "November 22",
            "en-GB" to "22 November",
            "de" to "22. November",
            "es" to "22 de noviembre",
            "ja" to "11\u670822\u65e5",
            "hu" to "november 22.",
        ).forEach { (tag, words) ->
            withClue(tag) { day.dayAndMonth(Locale.forLanguageTag(tag)) shouldBe words }
        }
    }
}
