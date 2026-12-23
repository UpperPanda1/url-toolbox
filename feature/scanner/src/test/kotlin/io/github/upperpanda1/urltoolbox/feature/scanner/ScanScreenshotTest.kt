package io.github.upperpanda1.urltoolbox.feature.scanner

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.data.ScanOutcome
import io.github.upperpanda1.urltoolbox.core.data.ScannedCode
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.CameraControls
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.CameraHardware
import okhttp3.OkHttp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every state of the Scan screen (ui-build-plan.md §5.3), with a drawn poster where the camera picture goes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class ScanScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    private class Shot(
        val state: ScanUiState = ScanUiState(),
        val view: ScanView = ScanView.Camera,
        val light: Boolean = false,
        val snap: Float = 0f,
    )

    private val shots =
        mapOf(
            "camera" to Shot(),
            "lightOn" to Shot(light = true),
            "sameCode" to Shot(ScanUiState(sameCodeInView = true)),
            "found" to Shot(ScanUiState(found = true), snap = 0.6f),
            "ask" to Shot(view = ScanView.Ask),
            "off" to Shot(view = ScanView.Off),
            "missing" to Shot(view = ScanView.Missing),
            "unavailable" to Shot(view = ScanView.Unavailable),
            "readingPicture" to Shot(ScanUiState(readingPicture = true)),
        )

    @Composable
    private fun Screen(
        shot: Shot,
        dark: Boolean,
        dynamicColor: Boolean = false,
    ) = UrlToolboxTheme(darkTheme = dark, dynamicColor = dynamicColor) {
        val controls =
            CameraControls().apply {
                started(hardware)
                if (shot.light) toggleLight()
            }
        ScanScreen(
            state = shot.state,
            view = shot.view,
            actions = ScanActions({}, {}, {}, {}, {}),
            navigation = ResultNavigation({ true }) { _, _ -> },
            onEvent = {},
        ) {
            CameraView(controls, shot.state.sameCodeInView, { shot.snap }, {}) { _, modifier -> Poster(modifier) }
        }
    }

    private val hardware =
        object : CameraHardware {
            override val hasLight = true
            override val maxZoom = 8f

            override fun setLight(on: Boolean) = Unit

            override fun setZoom(ratio: Float) = Unit
        }

    /** A bright wall with something like a code on it: the worst case for white text and pale brackets. */
    @Composable
    private fun Poster(modifier: Modifier) =
        Canvas(modifier) {
            drawRect(Color(0xFFE9E4DA))
            val cell = size.minDimension * 0.42f / CELLS
            val start = Offset((size.width - cell * CELLS) / 2, (size.height - cell * CELLS) / 2)
            for (x in 0 until CELLS) {
                for (y in 0 until CELLS) {
                    if ((x * 7 + y * 13 + x * y * 3) % 5 < 2) {
                        drawRect(Color.Black, start + Offset(x * cell, y * cell), Size(cell, cell))
                    }
                }
            }
        }

    private fun capture(
        name: String,
        shot: Shot,
        dark: Boolean,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) = captureRoboImage("src/test/screenshots/scan_$name.png", roborazziComposeOptions = options) {
        Screen(shot, dark, dynamicColor)
    }

    @Test
    fun everyState_light() = shots.forEach { (name, shot) -> capture("${name}_light", shot, dark = false) }

    @Test
    fun everyState_dark() = shots.forEach { (name, shot) -> capture("${name}_dark", shot, dark = true) }

    @Test
    fun camera_wallpaperColours() =
        capture("wallpaper_dark", shots.getValue("camera"), dark = true, dynamicColor = true)

    @Test
    @Config(sdk = [26])
    fun ask_android8() = capture("ask_android8", shots.getValue("ask"), dark = false, dynamicColor = true)

    @Test
    fun camera_fontScale2() =
        capture(
            "camera_fontScale2",
            shots.getValue("camera"),
            dark = false,
            options = RoborazziComposeOptions.Builder().fontScale(2f).build(),
        )

    @Test
    @Config(qualifiers = "w800dp-h340dp-xhdpi")
    fun camera_sideways() = capture("camera_sideways", shots.getValue("camera"), dark = false)

    @Test
    @Config(qualifiers = "w840dp-h1100dp-xhdpi")
    fun camera_tablet() = capture("camera_tablet", shots.getValue("camera"), dark = false)

    private fun sheet(
        name: String,
        sheet: ScanSheet,
        dark: Boolean,
    ) {
        compose.setContent { Screen(Shot(ScanUiState(sheet = sheet)), dark) }
        compose.waitForIdle()
        captureScreen("src/test/screenshots/scan_$name.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun captureScreen(path: String) = captureScreenRoboImage(path)

    private fun code(
        text: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ) = PictureCode(ScannedCode(text, format, ItemSource.IMAGE), PayloadParser.parse(text, format))

    private val several =
        ScanSheet.Choice(
            listOf(
                code("https://example.org/menu"),
                code("WIFI:S:Cafe Pixel;T:WPA;P:secret-word;;"),
                code("4006381333931", BarcodeFormat.EAN_13),
            ),
        )

    private fun result(text: String): ScanSheet.Result {
        val inspection = UrlEngineFactory.create().inspectUrl(text)
        val code = ScannedCode(text, BarcodeFormat.QR_CODE, ItemSource.CAMERA)
        return ScanSheet.Result(code, ScanOutcome(CodeReading(PayloadParser.parse(text), inspection), null), several)
    }

    @Test
    fun sheet_result_light() =
        sheet("sheetResult_light", result("http://shop.example.com/menu?utm_source=poster"), false)

    @Test
    fun sheet_result_dark() = sheet("sheetResult_dark", result("https://bit.ly/3xYz"), true)

    @Test
    fun sheet_choice_light() = sheet("sheetChoice_light", several, false)

    @Test
    fun sheet_choice_dark() = sheet("sheetChoice_dark", several, true)

    private companion object {
        const val CELLS = 21
    }
}
