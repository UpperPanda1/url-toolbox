package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.screenshots.recordScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h980dp-xhdpi")
class SettingsScreenshotTest {
    private fun capture(
        name: String,
        dark: Boolean,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
        content: @Composable () -> Unit = {
            SettingsWithLibrary(SettingsUiState(clearable = 12))
        },
    ) = recordScreen("src/test/screenshots/$name.png", options = options) {
        UrlToolboxTheme(darkTheme = dark, dynamicColor = dynamicColor, content = content)
    }

    /** High enough for all of it, down to the last row. */
    @Test
    @Config(qualifiers = "w411dp-h1150dp-xhdpi")
    fun settings_light() = capture("settings_light", dark = false)

    @Test
    @Config(qualifiers = "w411dp-h1150dp-xhdpi")
    fun settings_dark() = capture("settings_dark", dark = true)

    /** A full phone: the scans are still there, and so is the way to try again. */
    @Test
    fun settings_clearFailed() =
        capture("settings_clearFailed_light", dark = false) {
            SettingsWithLibrary(SettingsUiState(clearable = 12, clearFailed = true))
        }

    @Test
    fun settings_wallpaperColours() = capture("settings_wallpaper_dark", dark = true, dynamicColor = true)

    @Test
    @Config(sdk = [26])
    fun settings_android8() = capture("settings_android8", dark = false, dynamicColor = true)

    @Test
    @Config(qualifiers = "w840dp-h900dp-xhdpi")
    fun settings_tablet() = capture("settings_tablet", dark = false)

    @Test
    @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun settings_fontScale2() =
        capture("settings_fontScale2", false, options = RoborazziComposeOptions.Builder().fontScale(2f).build())

    @Test
    fun licences_light() = capture("licences_light", dark = false) { LicencesScreen({}) }

    @Test
    fun licences_dark() = capture("licences_dark", dark = true) { LicencesScreen({}) }
}

/** The screen as it is on a phone with 42 items, or in another state of the card Library. */
@Composable
internal fun SettingsWithLibrary(
    state: SettingsUiState = SettingsUiState(clearable = 12),
    library: TransferUiState = TransferUiState(items = 42),
) {
    val snackbar = remember { SnackbarHostState() }
    SettingsScreen(state, "1.0.0", {}, {}, {}, {}, { true }, snackbar = snackbar) {
        LibraryCard(library, {}, FileWindows({}, {}), snackbar)
    }
}
