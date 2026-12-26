package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class ReportFindingTest {
    private fun report(
        harmful: Int,
        suspicious: Int,
    ) = LinkReport(harmful, suspicious, scanners = 80, scannedAt = null, page = null)

    @Test
    fun finding_dependsOnHowManyCallItHarmful() {
        report(0, 0).finding().shouldBeNull()
        for ((votes, severity) in listOf(
            (0 to 1) to Severity.CAUTION,
            (0 to 9) to Severity.CAUTION,
            (1 to 0) to Severity.CAUTION,
            (1 to 9) to Severity.CAUTION,
            (2 to 0) to Severity.DANGER,
            (70 to 3) to Severity.DANGER,
        )) {
            withClue(votes) { report(votes.first, votes.second).finding()?.severity shouldBe severity }
        }
    }

    @Test
    fun finding_saysHowManyOfHowMany() {
        val finding = report(5, 2).finding().shouldNotBeNull()

        finding.kind shouldBe FindingKind.SCANNERS_FLAG_IT
        finding.evidence shouldBe "7/80"
    }

    /** Every verdict with every kind of report: worse or the same, never better. */
    @Test
    fun verdict_onlyEverGetsWorse() {
        val danger = report(2, 0).finding()
        val caution = report(1, 0).finding()
        for (before in Verdict.entries) {
            withClue(before) {
                before.with(null) shouldBe before
                before.with(danger) shouldBe Verdict.DANGER
                before.with(caution) shouldBe if (before == Verdict.DANGER) Verdict.DANGER else Verdict.CAUTION
                before.with(caution) shouldBeGreaterThanOrEqualTo before
            }
        }
    }
}
