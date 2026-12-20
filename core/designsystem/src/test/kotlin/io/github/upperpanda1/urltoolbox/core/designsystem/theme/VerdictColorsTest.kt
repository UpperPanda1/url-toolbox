package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class VerdictColorsTest {
    @Test
    fun verdictColors_matchDesignTokens() {
        // docs/design/ui-ux.md §3.1 and ui-build-plan.md §2.1
        for (colors in listOf(LightVerdictColors, DarkVerdictColors)) {
            colors.safe shouldBe Color(0xFF4FC9A4)
            colors.caution shouldBe Color(0xFFFFC94D)
            colors.danger shouldBe Color(0xFFE5484D)
            colors.onVerdict shouldBe Color(0xFF1A0E20)
        }
        LightVerdictColors.outline shouldBe Color(0xFF1A0E20)
        DarkVerdictColors.outline shouldBe Color.Transparent
    }

    @Test
    fun verdictColors_onVerdict_meetsTextContrastOnEveryVerdict() {
        for (colors in listOf(LightVerdictColors, DarkVerdictColors)) {
            for (fill in listOf(colors.safe, colors.caution, colors.danger)) {
                contrastRatio(colors.onVerdict, fill) shouldBeGreaterThanOrEqual 4.5
            }
        }
    }

    @Test
    fun verdictColors_lightOutline_edgesFillsOnLightSurface() {
        // Mint and Lemon can't edge themselves on Marshmallow (under 3:1), so the outline must.
        contrastRatio(LightVerdictColors.outline, BrandLightSurface) shouldBeGreaterThanOrEqual 3.0
    }

    @Test
    fun verdictColors_darkFills_edgeThemselvesOnDarkSurface() {
        for (fill in listOf(DarkVerdictColors.safe, DarkVerdictColors.caution, DarkVerdictColors.danger)) {
            contrastRatio(fill, BrandDarkSurface) shouldBeGreaterThanOrEqual 3.0
        }
    }

    @Test
    fun contrastRatio_knownPairs_matchWcagFormula() {
        contrastRatio(Color.Black, Color.White) shouldBe (21.0 plusOrMinus 0.01)
        contrastRatio(Color.White, Color.White) shouldBe (1.0 plusOrMinus 0.001)
        // Order of arguments doesn't matter.
        contrastRatio(Color(0xFF3B2A4F), Color(0xFFE5484D)) shouldBe (3.29 plusOrMinus 0.01)
        contrastRatio(Color(0xFFE5484D), Color(0xFF3B2A4F)) shouldBe (3.29 plusOrMinus 0.01)
    }
}
