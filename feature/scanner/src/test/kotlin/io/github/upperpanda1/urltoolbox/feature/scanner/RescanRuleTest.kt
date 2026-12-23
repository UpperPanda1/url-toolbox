package io.github.upperpanda1.urltoolbox.feature.scanner

import io.kotest.matchers.shouldBe
import org.junit.Test

class RescanRuleTest {
    private val rule = RescanRule(goneAfterMs = 1_500)

    @Test
    fun aNewCode_isAccepted_andTheSameOneInViewIsNot() {
        rule.accept("a", 1_000) shouldBe true
        rule.accept("a", 1_100) shouldBe false
        rule.accept("b", 1_200) shouldBe true
        rule.accept("a", 1_300) shouldBe true
    }

    /** Every sighting starts the wait again, so a code held in view for a minute is still one scan. */
    @Test
    fun aCodeHeldInView_neverCountsAgain() {
        rule.accept("a", 0) shouldBe true

        (1..600).none { rule.accept("a", it * 100L) } shouldBe true
    }

    @Test
    fun aCodeThatWasAwayLongEnough_countsAgain() {
        rule.accept("a", 0)
        rule.accept("a", 1_499) shouldBe false
        rule.accept("a", 1_499 + 1_500) shouldBe true
    }

    /** Someone reads a result for a minute, closes it, and the code is still in front of the camera. */
    @Test
    fun closingAResult_doesNotReopenTheCodeStillInView() {
        rule.accept("a", 0)
        rule.resume(60_000)

        rule.accept("a", 60_400) shouldBe false
        rule.accept("a", 60_800) shouldBe false
        rule.accept("b", 60_900) shouldBe true
    }

    @Test
    fun isWaiting_endsOnceTheCodeHasBeenAway() {
        rule.isWaiting(0) shouldBe false
        rule.accept("a", 1_000)
        rule.isWaiting(2_499) shouldBe true
        rule.isWaiting(2_500) shouldBe false
    }
}
