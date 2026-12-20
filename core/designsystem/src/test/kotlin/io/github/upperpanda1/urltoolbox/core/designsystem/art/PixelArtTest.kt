package io.github.upperpanda1.urltoolbox.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Test

class PixelArtTest {
    private fun grid(vararg marks: Pair<Int, String>): List<String> {
        val rows = MutableList(ART_GRID) { ".".repeat(ART_GRID) }
        marks.forEach { (row, text) -> rows[row] = text + ".".repeat(ART_GRID - text.length) }
        return rows
    }

    @Test
    fun toImageVector_drawsFillThenInk_inTheirColours() {
        val art = PixelArt("Dot", grid(0 to "of"))
        val vector = art.toImageVector(ink = Color.Black, fill = Color.Red, size = 48.dp)

        vector.defaultWidth shouldBe 48.dp
        vector.viewportWidth shouldBe ART_GRID.toFloat()
        val paths = vector.root.map { it as VectorPath }
        paths shouldHaveSize 2
        paths[0].fill shouldBe SolidColor(Color.Red)
        paths[1].fill shouldBe SolidColor(Color.Black)
    }

    @Test
    fun toImageVector_inkOnly_hasNoFillPath() {
        val vector = PixelArt("Dot", grid(3 to "o")).toImageVector(Color.Black, Color.Red, 24.dp)

        vector.root.map { (it as VectorPath).fill } shouldBe listOf(SolidColor(Color.Black))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelArt_wrongRowCount_isRejected() {
        PixelArt("Bad", grid(0 to "o").drop(1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelArt_wrongRowWidth_isRejected() {
        PixelArt("Bad", grid(0 to "o").toMutableList().also { it[4] = "." })
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelArt_unknownCharacter_isRejected() {
        PixelArt("Bad", grid(0 to "o", 1 to "#"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelArt_noInk_isRejected() {
        // Fill with no outline would draw a shapeless blob.
        PixelArt("Bad", grid(0 to "ff"))
    }
}
