package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.testing.scannedText
import io.github.upperpanda1.urltoolbox.core.ui.WordTabs
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Every state in ui-build-plan.md §7.5, from the real engine; each picture is opened and compared with the mock. A
 * picture that holds a whole code is scanned as well: one that looks right and can't be read is worthless.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class MakeCodeScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val engine by lazy { UrlEngineFactory.create() }
    private val read = ReadCodeText({ engine }, Dispatchers.Unconfined)

    @Before
    fun setUp() = initOkHttpForTests()

    private fun ready(
        text: String = LEMON,
        look: QrLook = QrLook.CLASSIC,
        asGiven: Boolean = false,
    ): MakeCodeUiState {
        val found = runBlocking { read(text, asGiven, emptySet()) } as CodeText.Ready
        val code = QrEncoder.encode(found.text)
        val shown =
            code?.let {
                val made = MadeCode(found.text, it, found.payload, found.inspection?.registrableDomain)
                CodeOnShow.Ready(made, found.inspection)
            }
        return MakeCodeUiState(text, shown ?: CodeOnShow.TooLong, look)
    }

    private fun states() =
        mapOf(
            "empty" to MakeCodeUiState(),
            "ready" to ready(),
            "candy" to ready(look = QrLook.CANDY).copy(saved = true),
            "tiles" to ready("Table 12\nPlease order at the counter", QrLook.TILES),
            "cleaned" to ready("https://shop.example.com/sale?utm_source=mail", QrLook.TILES),
            "handedOver" to ready(WIFI, asGiven = true),
            "dense" to ready("lemon tart ".repeat(80), QrLook.CANDY),
            "tooLong" to ready("lemon tart ".repeat(250)),
            "bengali" to ready("আমার সোনার বাংলা \uD83D\uDC1B", QrLook.CANDY),
        )

    private fun careful() = ready("http://shop.example.com:8080/cart")

    private fun danger() = ready("https://paypa1.com/login", QrLook.CANDY)

    private fun capture(
        name: String,
        state: MakeCodeUiState,
        darkTheme: Boolean = false,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
        scan: Boolean = true,
    ) {
        captureRoboImage(path(name), roborazziComposeOptions = options) { Screen(state, darkTheme, dynamicColor) }
        if (scan) shouldScanAs(name, state)
    }

    private fun path(name: String) = "src/test/screenshots/make_$name.png"

    private fun shouldScanAs(
        name: String,
        state: MakeCodeUiState,
    ) = withClue(name) {
        scannedText(File(path(name))) shouldBe (state.code as? CodeOnShow.Ready)?.made?.text
    }

    @Test
    fun everyState_light() = states().forEach { (name, state) -> capture("${name}_light", state) }

    @Test
    fun everyState_dark() = states().forEach { (name, state) -> capture("${name}_dark", state, darkTheme = true) }

    /** With the reasons above it the code is further down, so the window is higher. */
    @Test
    @Config(qualifiers = "w411dp-h1100dp-xhdpi")
    fun warnings_light() {
        capture("careful_light", careful())
        capture("danger_light", danger())
    }

    @Test
    @Config(qualifiers = "w411dp-h1100dp-xhdpi")
    fun warnings_dark() {
        capture("careful_dark", careful(), darkTheme = true)
        capture("danger_dark", danger(), darkTheme = true)
    }

    @Test
    fun wallpaperColours_dark() =
        capture("wallpaper_dark", ready(look = QrLook.CANDY), darkTheme = true, dynamicColor = true)

    @Test
    @Config(sdk = [26])
    fun ready_android8() = capture("ready_android8", ready(), dynamicColor = true)

    @Test
    @Config(qualifiers = "w840dp-h800dp-xhdpi")
    fun ready_tablet() = capture("ready_tablet", ready())

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun ready_smallPhone() = capture("ready_smallPhone", ready())

    /** Turned sideways the code starts below the edge; it is the scrolling that counts here. */
    @Test
    @Config(qualifiers = "w800dp-h411dp-xhdpi")
    fun ready_landscape() = capture("ready_landscape", ready(), scan = false)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun ready_fontScale2() =
        capture("ready_fontScale2", ready(), options = RoborazziComposeOptions.Builder().fontScale(2f).build())

    @Test
    @Config(qualifiers = "w411dp-h1000dp-xhdpi")
    fun looks_light() = captureLooks("looks_light", darkTheme = false)

    @Test
    @Config(qualifiers = "w411dp-h1000dp-xhdpi")
    fun looks_dark() = captureLooks("looks_dark", darkTheme = true)

    /** The Look card open. A semantics click, not a touch: no ripple, so the picture never depends on timing. */
    private fun captureLooks(
        name: String,
        darkTheme: Boolean,
    ) {
        val state = ready(look = QrLook.CANDY).copy(saved = true)
        compose.setContent { Screen(state, darkTheme, dynamicColor = false) }
        compose.onNodeWithContentDescription("Show Look").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(path(name))
        shouldScanAs(name, state)
    }

    private companion object {
        const val LEMON = "https://www.example.org/spring-recipes/lemon"
        const val WIFI = "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;"
    }
}

@Composable
private fun Screen(
    state: MakeCodeUiState,
    darkTheme: Boolean,
    dynamicColor: Boolean,
) = UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
    // The words as :app shows them.
    MakeCodeScreen(
        state,
        onEvent = {},
        onOpenSettings = {},
        header = { WordTabs(listOf("QR code", "Short link"), chosen = 0) {} },
    )
}
