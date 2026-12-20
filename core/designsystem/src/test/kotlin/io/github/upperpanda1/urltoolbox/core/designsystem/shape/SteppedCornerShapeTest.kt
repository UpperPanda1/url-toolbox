package io.github.upperpanda1.urltoolbox.core.designsystem.shape

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.kotest.matchers.collections.shouldContainInOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class SteppedCornerShapeTest {
    private val density = Density(1f)

    @Test
    fun steppedOutlinePoints_eachCorner_formsTwoStepStaircase() {
        val points = steppedOutlinePoints(width = 100f, height = 60f, step = 4f, steps = 2)

        points shouldHaveSize 20
        // Top-left, then the other three corners clockwise.
        points.shouldContainInOrder(
            Offset(0f, 8f),
            Offset(4f, 8f),
            Offset(4f, 4f),
            Offset(8f, 4f),
            Offset(8f, 0f),
            Offset(92f, 0f),
            Offset(92f, 4f),
            Offset(96f, 4f),
            Offset(96f, 8f),
            Offset(100f, 8f),
            Offset(100f, 52f),
            Offset(96f, 52f),
            Offset(96f, 56f),
            Offset(92f, 56f),
            Offset(92f, 60f),
            Offset(8f, 60f),
            Offset(8f, 56f),
            Offset(4f, 56f),
            Offset(4f, 52f),
            Offset(0f, 52f),
        )
    }

    @Test
    fun steppedOutlinePoints_threeSteps_hasDeeperCorners() {
        val points = steppedOutlinePoints(width = 50f, height = 50f, step = 2f, steps = 3)

        points shouldHaveSize 28
        points.take(7) shouldBe
            listOf(
                Offset(0f, 6f),
                Offset(2f, 6f),
                Offset(2f, 4f),
                Offset(4f, 4f),
                Offset(4f, 2f),
                Offset(6f, 2f),
                Offset(6f, 0f),
            )
    }

    @Test
    fun createOutline_largeEnough_isGenericCoveringWholeSize() {
        val outline =
            SteppedCornerShape(step = 4.dp, steps = 2)
                .createOutline(Size(100f, 60f), LayoutDirection.Ltr, density)

        outline.shouldBeInstanceOf<Outline.Generic>()
        outline.bounds shouldBe Rect(0f, 0f, 100f, 60f)
    }

    @Test
    fun createOutline_tooSmallSize_fallsBackToRectangle() {
        val outline =
            SteppedCornerShape(step = 4.dp, steps = 2)
                .createOutline(Size(6f, 6f), LayoutDirection.Ltr, density)

        outline.shouldBeInstanceOf<Outline.Rectangle>()
    }

    @Test
    fun snapStepToPixels_fractionalOrTiny_roundsToAtLeastOnePixel() {
        // 4 dp at 2.625x density is 10.5 px: steps must land on whole pixels to stay crisp.
        snapStepToPixels(10.5f) shouldBe 11f
        snapStepToPixels(10.4f) shouldBe 10f
        snapStepToPixels(0.3f) shouldBe 1f
    }

    @Test(expected = IllegalArgumentException::class)
    fun constructor_zeroSteps_isRejected() {
        SteppedCornerShape(step = 4.dp, steps = 0)
    }
}
