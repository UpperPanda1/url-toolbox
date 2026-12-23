package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import io.kotest.matchers.shouldBe
import org.junit.Test

class FrameGateTest {
    @Test
    fun pass_thirtyFramesASecond_letsTenThrough() {
        val gate = FrameGate()

        (0 until 30).count { gate.pass(it * 1_000L / 30) } shouldBe 10
    }

    @Test
    fun pass_firstFrame_isNeverHeldBack() {
        FrameGate().pass(5) shouldBe true
        FrameGate().pass(0) shouldBe true
    }

    @Test
    fun pass_exactlyOneIntervalLater_passes() {
        val gate = FrameGate(intervalMs = 100)
        gate.pass(1_000)

        gate.pass(1_099) shouldBe false
        gate.pass(1_100) shouldBe true
        gate.pass(1_150) shouldBe false
    }
}
