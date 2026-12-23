package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Shell goldens; each PNG is opened and checked when recorded (testing.md layer 4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xxhdpi")
class UrlToolboxShellScreenshotTest {
    @Test
    fun shell_phone_light() = capture("shell_phone_light") { Shell(darkTheme = false) }

    @Test
    fun shell_phone_dark() = capture("shell_phone_dark") { Shell(darkTheme = true) }

    @Test
    fun shell_fontScale2() =
        capture("shell_fontScale2", RoborazziComposeOptions.Builder().fontScale(2f).build()) {
            Shell(darkTheme = false)
        }

    @Test
    @Config(qualifiers = "w840dp-h600dp-xhdpi")
    fun shell_tablet_rail() = capture("shell_tablet_rail") { Shell(darkTheme = false) }

    @Composable
    private fun Shell(darkTheme: Boolean) {
        UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = false) {
            UrlToolboxShell(screens = remember { standInScreens(withButtons = false) })
        }
    }

    private fun capture(
        name: String,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
        content: @Composable () -> Unit,
    ) = captureRoboImage("src/test/screenshots/$name.png", roborazziComposeOptions = options, content = content)
}
