package io.github.upperpanda1.urltoolbox.feature.scanner

import io.kotest.matchers.shouldBe
import org.junit.Test

class CameraAccessTest {
    private fun access(
        hasCamera: Boolean = true,
        granted: Boolean = false,
        refused: Boolean = false,
        canExplain: Boolean = false,
    ) = cameraAccess(hasCamera, granted, refused, canExplain)

    @Test
    fun firstVisit_asks() {
        access() shouldBe CameraAccess.Ask
    }

    @Test
    fun refusedOnce_canAskAgain() {
        access(refused = true, canExplain = true) shouldBe CameraAccess.Ask
        // The same on the next visit, when this screen hasn't asked yet.
        access(canExplain = true) shouldBe CameraAccess.Ask
    }

    @Test
    fun refusedForGood_isOff_untilItIsTurnedOnInSettings() {
        access(refused = true) shouldBe CameraAccess.Off
        access(refused = true, granted = true) shouldBe CameraAccess.Ready
    }

    @Test
    fun noCamera_neverAsks() {
        access(hasCamera = false) shouldBe CameraAccess.Missing
        access(hasCamera = false, granted = true) shouldBe CameraAccess.Missing
    }
}
