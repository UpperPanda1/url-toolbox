package io.github.upperpanda1.urltoolbox.core.ui

import io.github.upperpanda1.urltoolbox.core.designsystem.art.LinkyPose
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.shouldBe
import org.junit.Test

class VerdictLookTest {
    @Test
    fun look_eachVerdict_hasItsWordPoseAndTone() {
        Verdict.SAFE.look() shouldBe VerdictLook(R.string.verdict_safe, LinkyPose.Happy, VerdictTone.Safe)
        Verdict.LOOKS_OKAY.look() shouldBe VerdictLook(R.string.verdict_looks_okay, LinkyPose.Happy, VerdictTone.Safe)
        Verdict.UNKNOWN.look() shouldBe VerdictLook(R.string.verdict_unknown, LinkyPose.Curious, VerdictTone.Neutral)
        Verdict.CAUTION.look() shouldBe VerdictLook(R.string.verdict_caution, LinkyPose.Wary, VerdictTone.Caution)
        Verdict.DANGER.look() shouldBe VerdictLook(R.string.verdict_danger, LinkyPose.Alarmed, VerdictTone.Danger)
    }
}
