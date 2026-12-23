package io.github.upperpanda1.urltoolbox.core.model

import io.kotest.matchers.shouldBe
import org.junit.Test

class SeverityTest {
    @Test
    fun severity_order_isInfoCautionDanger() {
        // Scoring compares severities by ordinal, so the order is part of the contract.
        Severity.entries shouldBe listOf(Severity.INFO, Severity.CAUTION, Severity.DANGER)
    }

    @Test
    fun verdict_order_isBestToWorst() {
        Verdict.entries shouldBe
            listOf(Verdict.SAFE, Verdict.LOOKS_OKAY, Verdict.UNKNOWN, Verdict.CAUTION, Verdict.DANGER)
    }
}
