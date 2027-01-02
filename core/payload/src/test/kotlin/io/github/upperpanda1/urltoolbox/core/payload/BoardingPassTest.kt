package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.time.LocalDate

/** IATA Resolution 792, by the example in its Implementation Guide 7 (whose print has two blanks too many). */
class BoardingPassTest {
    private fun pass(text: String) = PayloadParser.parse(text, BarcodeFormat.PDF_417)

    @Test
    fun theExampleOfTheGuide() {
        pass("M1LEOPOLD/EMR         EZQ7O92 GVALHRBA 00723319C002F00009100") shouldBe
            Payload.BoardingPass("EMR LEOPOLD", listOf(FlightLeg("BA 723", "GVA", "LHR", 319, "2F")))
    }

    @Test
    fun anotherOne_withMoreBehindIt() {
        pass("M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 106>60000") shouldBe
            Payload.BoardingPass("LUC DESMARAIS", listOf(FlightLeg("AC 834", "YUL", "FRA", 326, "1A")))
    }

    @Test
    fun twoFlights() {
        val first = "M2DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 104ABCD"
        val second = "DEF456 FRAGVALH 3664A327C012C0002 100"
        pass(first + second) shouldBe
            Payload.BoardingPass(
                "LUC DESMARAIS",
                listOf(
                    FlightLeg("AC 834", "YUL", "FRA", 326, "1A"),
                    FlightLeg("LH 3664A", "FRA", "GVA", 327, "12C"),
                ),
            )
    }

    /** No seat yet, no date, one name. */
    @Test
    fun blanks_areLeftOut() {
        pass("M1MADONNA              ABC123 YULFRAAC 0834    J    0025 000") shouldBe
            Payload.BoardingPass("MADONNA", listOf(FlightLeg("AC 834", "YUL", "FRA", null, null)))
    }

    @Test
    fun whatDoesntFit_staysText() {
        for (text in listOf(
            "M1",
            "M1 is a motorway",
            "M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 10",
            "M1DESMARAIS/LUC       EABC123 yulfraAC 0834 326J001A0025 100",
            "M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 400J001A0025 100",
            "M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 000J001A0025 100",
            "M0DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 100",
            "M2DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 100",
            "M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 1ZZ",
        )) {
            withClue(text) { pass(text).shouldBeInstanceOf<Payload.Text>() }
        }
    }

    @Test
    fun theLineThatNamesIt() {
        pass("M1LEOPOLD/EMR         EZQ7O92 GVALHRBA 00723319C002F00009100").headline() shouldBe
            "BA 723 \u00B7 GVA to LHR".replace(" to ", " \u2192 ")
    }

    /** The pass has no year. The nearest one is meant, and it decides which day the 60th is. */
    @Test
    fun theDay_isTheOneNearestToNow() {
        fun day(
            ofYear: Int,
            now: String,
        ) = nearestDay(ofYear, LocalDate.parse(now))?.toString()
        day(326, "2026-11-20") shouldBe "2026-11-22"
        day(3, "2026-12-30") shouldBe "2027-01-03"
        day(364, "2027-01-02") shouldBe "2026-12-30"
        day(60, "2028-02-20") shouldBe "2028-02-29"
        day(60, "2027-02-20") shouldBe "2027-03-01"
        // Only a leap year has it.
        day(366, "2028-12-20") shouldBe "2028-12-31"
        day(366, "2027-01-10") shouldBe "2028-12-31"
        day(366, "2026-01-10") shouldBe null
    }
}
