package io.github.upperpanda1.urltoolbox.core.designsystem.art

import androidx.compose.ui.graphics.Color
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.BrandDarkPrimary
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.BrandDarkPrimaryContainer
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.BrandLightPrimary
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.BrandLightPrimaryContainer
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.contrastRatio
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class LinkyTest {
    private fun cellsWhere(test: (pose: Char, body: Char, row: Int, col: Int) -> Boolean): List<String> =
        LinkyPose.entries.flatMap { pose ->
            val rows = Linky.art(pose).rows
            rows.indices.flatMap { r ->
                rows[r].indices.mapNotNull { c ->
                    if (test(rows[r][c], Linky.bodyOf(pose)[r][c], r, c)) "$pose ($r, $c)" else null
                }
            }
        }

    @Test
    fun poses_matchTheBodyOutsideTheFace() {
        cellsWhere { pose, body, r, c -> (r !in Linky.faceRows || c !in Linky.faceCols) && pose != body }
            .shouldBeEmpty()
    }

    @Test
    fun poses_onlyDrawInkOnTheFill() {
        // A face is drawn on the body: it never cuts holes in it or spills outside it.
        cellsWhere { pose, body, _, _ -> pose != body && !(body == 'f' && pose == 'o') }.shouldBeEmpty()
    }

    @Test
    fun poses_areAllDifferent() {
        LinkyPose.entries
            .map { Linky.art(it).rows }
            .toSet()
            .size shouldBe LinkyPose.entries.size
    }

    @Test
    fun poses_eachDrawAFace() {
        cellsWhere { pose, body, _, _ -> pose != body }.map { it.substringBefore(' ') }.toSet() shouldBe
            LinkyPose.entries.map { it.toString() }.toSet()
    }

    @Test
    fun linkyFill_brandFallback_usesPrimaryContainerInBothThemes() {
        linkyFill(BrandLightPrimaryContainer, BrandLightPrimary) shouldBe BrandLightPrimaryContainer
        linkyFill(BrandDarkPrimaryContainer, BrandDarkPrimary) shouldBe BrandDarkPrimaryContainer
    }

    @Test
    fun linkyFill_darkContainer_fallsBackToPrimary() {
        // Wallpaper colours in the dark theme give a dark container (tone 30) and a light primary (tone 80).
        val darkContainer = Color(0xFF6B2C47)
        val lightPrimary = Color(0xFFFFB0CA)

        linkyFill(darkContainer, lightPrimary) shouldBe lightPrimary
    }

    @Test
    fun linkyFill_neitherReadable_takesTheHigherContrast() {
        val dim = Color(0xFF4A3A5E)
        val dimmer = Color(0xFF3F2E54)

        linkyFill(dimmer, dim) shouldBe dim
        linkyFill(dim, dimmer) shouldBe dim
    }

    @Test
    fun linkyFill_choice_keepsTheInkReadable() {
        listOf(
            linkyFill(BrandLightPrimaryContainer, BrandLightPrimary),
            linkyFill(Color(0xFF6B2C47), Color(0xFFFFB0CA)),
        ).forEach { contrastRatio(LinkyInk, it) shouldBeGreaterThanOrEqual LINKY_MIN_CONTRAST }
    }

    @Test
    fun faces_fitTheirPlaceOnTheBody() {
        // The patch lies wholly on the fill, so any mark on it is part of the face.
        for (r in Linky.faceRows) for (c in Linky.faceCols) Linky.body[r][c] shouldBe 'f'
    }

    @Test
    fun nextLink_isMissingOnlyWhenTheDestinationIsUnknown() {
        LinkyPose.entries.filter { pose -> Linky.art(pose).rows.any { DOT in it } } shouldBe listOf(LinkyPose.Curious)
        // Both ends of the chain reach the edges of the picture, except the open one.
        Linky.body.any { it.first() == 'o' } shouldBe true
        Linky.body.any { it.last() == 'o' } shouldBe true
        Linky.openBody.any { it.last() != '.' } shouldBe false
    }
}
