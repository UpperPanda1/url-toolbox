package io.github.upperpanda1.urltoolbox.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.Test

class PixelArtTest {
    @Test
    fun toImageVector_drawsFillThenInkThenDots_inTheirColours() {
        val vector =
            PixelArt("Dot", listOf("of.", "..d")).toImageVector(Color.Black, Color.Red, Color.Blue, pixel = 2.dp)

        vector.defaultWidth shouldBe 6.dp
        vector.defaultHeight shouldBe 4.dp
        vector.viewportWidth shouldBe 3f
        vector.viewportHeight shouldBe 2f
        vector.root.map { (it as VectorPath).fill } shouldBe
            listOf(SolidColor(Color.Red), SolidColor(Color.Black), SolidColor(Color.Blue))
    }

    @Test
    fun toImageVector_inkOnly_hasOnePath() {
        val vector = PixelArt("Dot", listOf(".o")).toImageVector(Color.Black, Color.Red, Color.Blue, 1.dp)

        vector.root.map { (it as VectorPath).fill } shouldBe listOf(SolidColor(Color.Black))
    }

    @Test
    fun pixelArt_badRows_areRejected() {
        // No rows, rows of different length, an unknown mark, and no ink (a shapeless blob).
        for (rows in listOf(emptyList(), listOf("oo", "o"), listOf("o#"), listOf("ff"))) {
            shouldThrow<IllegalArgumentException> { PixelArt("Bad", rows) }
        }
    }
}
