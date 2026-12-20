package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Golden images for the shared link text and verdict card; every PNG is opened and checked when recorded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xxhdpi")
class CoreUiScreenshotTest {
    @Test
    fun verdictCards_light() = capture("verdictCards_light") { Cards(darkTheme = false) }

    @Test
    fun verdictCards_dark() = capture("verdictCards_dark") { Cards(darkTheme = true) }

    @Test
    fun verdictCard_longLink_fontScale2() =
        capture("verdictCard_longLink_fontScale2", RoborazziComposeOptions.Builder().fontScale(2f).build()) {
            Screen(darkTheme = false) {
                VerdictCard(
                    Verdict.CAUTION,
                    "https://login.secure-account-update.example.co.uk/verify/session/" +
                        "a8f3c2d1e9b7/continue?redirect=%2Fhome&lang=en&ref=mail#top",
                    "example.co.uk",
                )
            }
        }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun verdictCards_tablet() = capture("verdictCards_tablet") { Cards(darkTheme = false) }

    private fun capture(
        name: String,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
        content: @Composable () -> Unit,
    ) = captureRoboImage("src/test/screenshots/$name.png", roborazziComposeOptions = options, content = content)
}

@Composable
private fun Screen(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = false) {
        Surface {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) { content() }
        }
    }
}

@Composable
private fun Cards(darkTheme: Boolean) =
    Screen(darkTheme) {
        VerdictCard(
            Verdict.SAFE,
            "https://bit.ly/3xYz",
            "bit.ly",
            goesTo = "https://www.example.org/articles/spring-recipes",
            goesToDomain = "example.org",
        )
        VerdictCard(Verdict.LOOKS_OKAY, "https://shop.example.co.uk/deal?id=1", "example.co.uk")
        VerdictCard(
            Verdict.CAUTION,
            "https://example.com/ab\u200Bc",
            "example.com",
            message = "We couldn't finish checking this link.",
        )
        VerdictCard(Verdict.DANGER, "https://paypa1-login.example.net/sign\u202Ein", "example.net")
    }
