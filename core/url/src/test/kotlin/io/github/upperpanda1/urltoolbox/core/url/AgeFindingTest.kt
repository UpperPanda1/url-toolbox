package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate

/** What the age of a site means for a verdict (M7c plan, D1 and D2). */
class AgeFindingTest {
    private fun aged(days: Long) = AgeAnswer.Registered(LocalDate.of(2027, 1, 2).minusDays(days), days)

    private val new = Finding(FindingKind.NEW_SITE, Severity.CAUTION, "example.net")

    private fun found(
        kind: FindingKind,
        severity: Severity = Severity.CAUTION,
    ) = listOf(Finding(kind, severity, "x"))

    @Test
    fun finding_underThirtyDays_isACautionThatNamesTheSite() {
        for (days in listOf(0L, 1L, 29L)) withClue("$days") { aged(days).finding("example.net") shouldBe new }
        for (days in listOf(30L, 182L, 11_000L)) withClue("$days") { aged(days).finding("example.net").shouldBeNull() }
    }

    @Test
    fun finding_noDate_isNone() {
        for (answer in listOf(
            AgeAnswer.NotFound,
            AgeAnswer.NoDate,
            AgeAnswer.Refused,
            AgeAnswer.ServiceDown,
            AgeAnswer.Unreachable(timedOut = true),
        )) {
            withClue("$answer") { answer.finding("example.net").shouldBeNull() }
        }
    }

    @Test
    fun isYoung_fromAMonthToHalfAYear() {
        mapOf(29L to false, 30L to true, 182L to true, 183L to false).forEach { (days, young) ->
            withClue("$days") { aged(days).isYoung shouldBe young }
        }
    }

    @Test
    fun withNewSite_neverMakesAVerdictBetter() {
        mapOf(
            Verdict.SAFE to Verdict.CAUTION,
            Verdict.LOOKS_OKAY to Verdict.CAUTION,
            Verdict.UNKNOWN to Verdict.CAUTION,
            Verdict.CAUTION to Verdict.CAUTION,
            Verdict.DANGER to Verdict.DANGER,
        ).forEach { (before, after) ->
            withClue("$before") {
                before.withNewSite(new, beside = emptyList()) shouldBe after
                before.withNewSite(null, beside = found(FindingKind.BRAND_NAME)) shouldBe before
            }
        }
    }

    @Test
    fun withNewSite_besideAnImitation_isADanger() {
        for (kind in listOf(
            FindingKind.TYPOSQUAT,
            FindingKind.BRAND_NAME,
            FindingKind.BRAND_IN_SUBDOMAIN,
            FindingKind.CONFUSABLE_LOOKALIKE,
            FindingKind.FAKE_ENDING,
            FindingKind.PUNYCODE_HOST,
        )) {
            withClue("$kind") { Verdict.CAUTION.withNewSite(new, beside = found(kind)) shouldBe Verdict.DANGER }
        }
    }

    @Test
    fun withNewSite_besideAnythingElse_staysACaution() {
        for (kind in listOf(FindingKind.PLAIN_HTTP, FindingKind.HTTPS_DOWNGRADE, FindingKind.SCANNERS_FLAG_IT)) {
            withClue("$kind") { Verdict.CAUTION.withNewSite(new, beside = found(kind)) shouldBe Verdict.CAUTION }
        }
        // `münchen.example`: letters that pass for no others are only a note.
        Verdict.LOOKS_OKAY.withNewSite(new, found(FindingKind.PUNYCODE_HOST, Severity.INFO)) shouldBe Verdict.CAUTION
    }
}
