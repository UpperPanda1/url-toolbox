package io.github.upperpanda1.urltoolbox.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Test

class PixelIconTest {
    private val blank = List(16) { ".".repeat(16) }

    @Test
    fun pixelIcon_validGrid_isA24dpVectorOn16UnitViewport() {
        val icon = pixelIcon("Dot", blank.toMutableList().also { it[0] = "#" + ".".repeat(15) })

        icon.name shouldBe "Dot"
        icon.defaultWidth shouldBe 24.dp
        icon.defaultHeight shouldBe 24.dp
        icon.viewportWidth shouldBe 16f
        icon.viewportHeight shouldBe 16f
    }

    @Test
    fun pixelRuns_mergesAdjacentPixelsInARow() {
        pixelRuns(listOf(".##..###", "........", "#......#")) shouldBe
            listOf(
                PixelRun(row = 0, start = 1, length = 2),
                PixelRun(row = 0, start = 5, length = 3),
                PixelRun(row = 2, start = 0, length = 1),
                PixelRun(row = 2, start = 7, length = 1),
            )
    }

    @Test
    fun pixelIcon_onePixel_drawsOneUnitSquare() {
        val icon = pixelIcon("Dot", blank.toMutableList().also { it[3] = "..#" + ".".repeat(13) })
        val path = icon.root.first() as VectorPath

        path.pathData shouldBe
            listOf(
                PathNode.MoveTo(2f, 3f),
                PathNode.RelativeHorizontalTo(1f),
                PathNode.RelativeVerticalTo(1f),
                PathNode.RelativeHorizontalTo(-1f),
                PathNode.Close,
            )
    }

    @Test
    fun pixelIcons_onlyBackMirrorsInRightToLeft() {
        PixelIcons.all.filter { it.autoMirror }.map { it.name } shouldBe listOf("Back")
    }

    @Test
    fun pixelRuns_otherCharacter_findsOnlyThatCharacter() {
        pixelRuns(listOf("of.oo"), 'o') shouldBe
            listOf(PixelRun(row = 0, start = 0, length = 1), PixelRun(row = 0, start = 3, length = 2))
    }

    @Test
    fun verdictDanger_differsFromClose() {
        // Danger sits on reason rows beside a Close button in dialogs; the two must not look alike.
        fun pathOf(icon: ImageVector) = (icon.root.first() as VectorPath).pathData

        pathOf(PixelIcons.VerdictDanger) shouldNotBe pathOf(PixelIcons.Close)
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelIcon_wrongRowCount_isRejected() {
        pixelIcon("Bad", blank.drop(1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelIcon_wrongRowWidth_isRejected() {
        pixelIcon("Bad", blank.toMutableList().also { it[5] = ".".repeat(15) })
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelIcon_unknownCharacter_isRejected() {
        // The grid also has a valid filled pixel, so only the bad character can make it fail.
        pixelIcon("Bad", blank.toMutableList().also { it[5] = "x#" + ".".repeat(14) })
    }

    @Test(expected = IllegalArgumentException::class)
    fun pixelIcon_emptyGrid_isRejected() {
        pixelIcon("Bad", blank)
    }

    @Test
    fun pixelIcons_allBuildWithTheirNames() {
        PixelIcons.all.map { it.name } shouldBe
            listOf(
                "Scan",
                "Check",
                "Make",
                "Library",
                "Settings",
                "Back",
                "Close",
                "VerdictInfo",
                "VerdictCaution",
                "VerdictDanger",
                "Delete",
                "Folder",
                "Tag",
                "Tick",
            )
    }

    @Test
    fun codeIcons_allBuildWithTheirNames() {
        CodeIcons.all.map { it.name } shouldBe
            listOf(
                "Light",
                "Image",
                "Wifi",
                "Contact",
                "Mail",
                "Phone",
                "Message",
                "Place",
                "Event",
                "Product",
                "Text",
                "Link",
                "Key",
                "Sim",
                "Pay",
                "Ticket",
            )
    }
}
