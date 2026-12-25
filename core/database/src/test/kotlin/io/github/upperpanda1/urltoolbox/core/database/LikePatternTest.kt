package io.github.upperpanda1.urltoolbox.core.database

import io.kotest.matchers.shouldBe
import org.junit.Test

class LikePatternTest {
    @Test
    fun prefixOf_isWhatWasTyped_andAnythingAfterIt() {
        LikePattern.prefixOf(" Wi-Fi ") shouldBe "Wi-Fi%"
    }

    @Test
    fun signsWithAMeaning_areEscaped() {
        LikePattern.prefixOf("100%_a\\") shouldBe "100\\%\\_a\\\\%"
    }
}
