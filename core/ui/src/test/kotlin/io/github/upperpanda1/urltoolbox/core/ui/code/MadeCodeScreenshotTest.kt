package io.github.upperpanda1.urltoolbox.core.ui.code

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.ui.picture.scannedText
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A code as people see it. Every picture is scanned: one that looks right and can't be read is worthless. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h700dp-xhdpi")
class MadeCodeScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun made(text: String) =
        MadeCode(text, requireNotNull(QrEncoder.encode(text)), PayloadParser.parse(text), "example.org")

    private fun shouldScanAs(
        name: String,
        text: String,
    ) = withClue(name) { BitmapFactory.decodeFile(path(name)).scannedText() shouldBe text }

    private fun path(name: String) = "src/test/screenshots/code_$name.png"

    @Composable
    private fun Answer(
        text: String,
        look: QrLook,
        dark: Boolean,
        dynamic: Boolean,
    ) = UrlToolboxTheme(darkTheme = dark, dynamicColor = dynamic) {
        Surface {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                MadeCodeAnswer(made(text), look, PictureActions({ _, _, _ -> }, { _, _ -> }), captioned = true)
            }
        }
    }

    private enum class Colours { Light, Dark, WallpaperDark }

    private fun capture(
        name: String,
        text: String,
        look: QrLook,
        colours: Colours = Colours.Light,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) {
        captureRoboImage(path(name), roborazziComposeOptions = options) {
            Answer(text, look, dark = colours != Colours.Light, dynamic = colours == Colours.WallpaperDark)
        }
        shouldScanAs(name, text)
    }

    @Test
    fun everyLook_light() = QrLook.entries.forEach { capture("${it.name.lowercase()}_light", LEMON, it) }

    @Test
    fun everyLook_dark() = QrLook.entries.forEach { capture("${it.name.lowercase()}_dark", WIFI, it, Colours.Dark) }

    @Test
    fun wallpaperColours_dark() = capture("wallpaper_dark", LEMON, QrLook.CANDY, Colours.WallpaperDark)

    @Test
    fun aLongText_isDrawnPlain() = capture("dense_light", "lemon tart ".repeat(100), QrLook.CANDY)

    @Test
    fun fontScale2() =
        capture(
            "fontScale2",
            LEMON,
            QrLook.TILES,
            options = RoborazziComposeOptions.Builder().fontScale(2f).build(),
        )

    @Test
    @Config(qualifiers = "w411dp-h800dp-xhdpi")
    fun fullScreen() = captureFullScreen("fullScreen", LEMON, dark = false)

    /** White in dark mode as well, with writing that can be read on it. */
    @Test
    @Config(qualifiers = "w411dp-h800dp-xhdpi")
    fun fullScreen_dark() = captureFullScreen("fullScreen_dark", WIFI, dark = true)

    @Test
    @Config(qualifiers = "w800dp-h411dp-xhdpi")
    fun fullScreen_landscape() = captureFullScreen("fullScreen_landscape", LEMON, dark = false)

    private fun captureFullScreen(
        name: String,
        text: String,
        dark: Boolean,
    ) {
        compose.setContent {
            UrlToolboxTheme(darkTheme = dark, dynamicColor = false) { FullScreenCode(made(text), QrLook.CANDY) {} }
        }
        compose.onNodeWithTag("code_full_screen").captureRoboImage(path(name))
        shouldScanAs(name, text)
    }

    private companion object {
        const val LEMON = "https://www.example.org/spring-recipes/lemon"
        const val WIFI = "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;"
    }
}
