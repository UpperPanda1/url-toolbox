package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import org.junit.Test

class TypeTest {
    private val roles: Map<String, TextStyle> =
        with(UrlToolboxTypography) {
            mapOf(
                "displayLarge" to displayLarge,
                "displayMedium" to displayMedium,
                "displaySmall" to displaySmall,
                "headlineLarge" to headlineLarge,
                "headlineMedium" to headlineMedium,
                "headlineSmall" to headlineSmall,
                "titleLarge" to titleLarge,
                "titleMedium" to titleMedium,
                "titleSmall" to titleSmall,
                "bodyLarge" to bodyLarge,
                "bodyMedium" to bodyMedium,
                "bodySmall" to bodySmall,
                "labelLarge" to labelLarge,
                "labelMedium" to labelMedium,
                "labelSmall" to labelSmall,
            )
        }

    @Test
    fun typography_pixelFont_onExactlyDisplayAndHeadlineRoles() {
        val pixelRoles = roles.filterValues { it.fontFamily == PixelifySans }.keys
        pixelRoles shouldBe
            setOf(
                "displayLarge",
                "displayMedium",
                "displaySmall",
                "headlineLarge",
                "headlineMedium",
                "headlineSmall",
            )
    }

    @Test
    fun typography_pixelFont_onlyOnRolesAtLeast22sp() {
        for ((name, style) in roles) {
            if (style.fontFamily == PixelifySans) {
                check(style.fontSize.value >= 22f) { "$name uses the pixel font at ${style.fontSize}" }
            }
        }
    }

    @Test
    fun typography_pixelRoles_useMediumWeightAndNoTracking() {
        for (style in roles.values.filter { it.fontFamily == PixelifySans }) {
            style.fontWeight shouldBe FontWeight.Medium
            style.letterSpacing shouldBe 0.sp
        }
    }

    /** Joined, "fi" is one shape that reads as an A: "this file" was "this Ale" (ui-build-plan.md §12.7). */
    @Test
    fun typography_pixelRoles_neverJoinLetters() {
        for (style in roles.values.filter { it.fontFamily == PixelifySans }) {
            requireNotNull(style.fontFeatureSettings) shouldContain "liga 0"
        }
    }

    @Test
    fun typography_otherRoles_keepPlatformFont() {
        for (style in roles.values.filter { it.fontFamily != PixelifySans }) {
            style.fontFamily shouldNotBe JetBrainsMono
        }
    }

    @Test
    fun urlTextStyle_isMonoWithLigaturesOff() {
        UrlTextStyle.fontFamily shouldBe JetBrainsMono
        UrlTextStyle.fontSize shouldBe 15.sp
        UrlTextStyle.lineHeight shouldBe 22.sp
        val features = requireNotNull(UrlTextStyle.fontFeatureSettings)
        features shouldContain "calt 0"
        features shouldContain "liga 0"
    }
}
