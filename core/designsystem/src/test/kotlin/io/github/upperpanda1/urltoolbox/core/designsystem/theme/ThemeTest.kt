package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ThemeTest {
    @get:Rule
    val compose = createComposeRule()

    private class Captured(
        val scheme: ColorScheme,
        val verdict: VerdictColors,
    )

    private fun capture(
        darkTheme: Boolean,
        dynamicColor: Boolean,
    ): Captured {
        var captured: Captured? = null
        compose.setContent {
            UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
                captured = Captured(MaterialTheme.colorScheme, MaterialTheme.verdictColors)
            }
        }
        compose.waitForIdle()
        return requireNotNull(captured)
    }

    @Test
    @Config(sdk = [37])
    fun theme_dynamicColorOnApi31Plus_usesDynamicScheme() {
        var expected: ColorScheme? = null
        var actual: ColorScheme? = null
        compose.setContent {
            expected = dynamicLightColorScheme(LocalContext.current)
            UrlToolboxTheme(darkTheme = false, dynamicColor = true) { actual = MaterialTheme.colorScheme }
        }
        compose.waitForIdle()

        requireNotNull(actual).primary shouldBe requireNotNull(expected).primary
    }

    @Test
    @Config(sdk = [26])
    fun theme_api26_usesBrandFallbackEvenWhenDynamicRequested() {
        val captured = capture(darkTheme = false, dynamicColor = true)

        captured.scheme.primary shouldBe BrandLightPrimary
        captured.scheme.primary shouldNotBe Color(0xFF6750A4) // Material's default purple
        captured.scheme.primaryContainer shouldBe Color(0xFFFF8FB8) // Bubblegum
        captured.scheme.background shouldBe Color(0xFFFFF6FA) // Marshmallow
        captured.verdict shouldBe LightVerdictColors
    }

    @Test
    @Config(sdk = [37])
    fun theme_dynamicColorOff_usesBrandFallback() {
        capture(darkTheme = false, dynamicColor = false).scheme.primary shouldBe BrandLightPrimary
    }

    @Test
    @Config(sdk = [37])
    fun theme_darkFallback_usesDarkSchemeAndVerdictColors() {
        val captured = capture(darkTheme = true, dynamicColor = false)

        captured.scheme.primary shouldBe BrandDarkPrimary
        captured.scheme.surface shouldBe BrandDarkSurface
        captured.verdict shouldBe DarkVerdictColors
    }

    @Test
    @Config(sdk = [37])
    fun theme_typography_isUrlToolboxTypography() {
        var typographyMatches = false
        compose.setContent {
            UrlToolboxTheme { typographyMatches = MaterialTheme.typography == UrlToolboxTypography }
        }
        compose.waitForIdle()

        typographyMatches shouldBe true
    }
}
