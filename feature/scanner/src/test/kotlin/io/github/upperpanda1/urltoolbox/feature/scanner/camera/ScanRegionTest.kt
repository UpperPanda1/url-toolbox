package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import io.kotest.matchers.shouldBe
import org.junit.Test

class ScanRegionTest {
    private fun side(region: Region) = region.right - region.left

    /**
     * A phone held upright: 1280 x 960 frames turned by 90 degrees, in a 400 x 800 view. Upright the picture is
     * 960 x 1280, scaled by 800 / 1280 = 0.625 to cover the view, so 250 on screen are 400 of its pixels.
     */
    @Test
    fun uprightPhone_isTheSquareInTheMiddle() {
        val region = scanRegion(1280, 960, 90, Viewfinder(400f, 800f, 250f), margin = 0f)

        region shouldBe Region(440, 280, 840, 680)
    }

    @Test
    fun margin_isAddedOnEachSide() {
        side(scanRegion(1280, 960, 90, Viewfinder(400f, 800f, 250f), margin = 0.1f)) shouldBe 480
    }

    @Test
    fun turnedTheOtherWay_isTheSame() {
        val view = Viewfinder(400f, 800f, 250f)

        scanRegion(1280, 960, 270, view) shouldBe scanRegion(1280, 960, 90, view)
        scanRegion(1280, 960, 180, view) shouldBe scanRegion(1280, 960, 0, view)
    }

    /** Sideways the frame isn't turned: 1280 wide on 800 is the same scale, here limited by the width. */
    @Test
    fun sidewaysPhone_usesTheFrameAsItIs() {
        val region = scanRegion(1280, 960, 0, Viewfinder(800f, 400f, 250f), margin = 0f)

        region shouldBe Region(440, 280, 840, 680)
    }

    /** What isn't on screen is never read, however big the margin. */
    @Test
    fun margin_neverReachesBeyondTheScreen() {
        // 400 across at 0.625 are 640 pixels.
        side(scanRegion(1280, 960, 90, Viewfinder(400f, 800f, 390f), margin = 0.5f)) shouldBe 640
    }

    @Test
    fun region_staysInsideTheFrame_whateverTheNumbers() {
        val sizes = listOf(640 to 480, 1280 to 960, 1920 to 1080, 480 to 640, 1 to 1)
        val views = listOf(Viewfinder(400f, 800f, 250f), Viewfinder(1200f, 300f, 200f), Viewfinder(300f, 300f, 300f))
        for ((width, height) in sizes) {
            for (view in views) {
                for (rotation in listOf(0, 90, 180, 270)) {
                    val region = scanRegion(width, height, rotation, view)
                    val inside = region.left >= 0 && region.top >= 0 && region.right <= width && region.bottom <= height
                    (inside && region.right > region.left && region.bottom > region.top) shouldBe true
                }
            }
        }
    }

    /** Before the first layout the view has no size; then the whole frame is better than nothing. */
    @Test
    fun viewWithoutASize_readsTheWholeFrame() {
        scanRegion(1280, 960, 90, Viewfinder(0f, 0f, 0f)) shouldBe Region(0, 0, 1280, 960)
    }
}
