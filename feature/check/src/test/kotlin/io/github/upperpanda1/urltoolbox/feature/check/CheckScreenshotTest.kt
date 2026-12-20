package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every Check screen state in ui-build-plan.md §4.11, each opened and looked at when recorded. States
 * are built from the real engine, so the cards, reasons and cleaned rows are the ones a reader gets.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h1100dp-xxhdpi")
class CheckScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = initOkHttpForTests()

    private fun checked(text: String) = CheckResult.Checked(engine.inspectOffline(text))

    private val shortLink = "https://bit.ly/3xYz?utm_source=newsletter"
    private val tracedHops =
        listOf(
            Hop("https://bit.ly/3xYz", 301, LeftBy.REDIRECT),
            Hop("https://www.example.org/spring-recipes", 200),
        )

    private fun states() =
        mapOf(
            "empty" to CheckUiState(),
            "looksOkay" to
                CheckUiState("https://shop.example.co.uk/deal?id=1", checked("https://shop.example.co.uk/deal?id=1")),
            "careful" to
                CheckUiState(
                    "http://shop.example.com:8080/cart?utm_source=mail&utm_campaign=sale&fbclid=abc",
                    checked("http://shop.example.com:8080/cart?utm_source=mail&utm_campaign=sale&fbclid=abc"),
                ),
            "danger" to CheckUiState("https://paypa1.com/signin", checked("https://paypa1.com/signin")),
            "notWeb" to CheckUiState("mailto:hello@example.com", checked("mailto:hello@example.com")),
            "tracing" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Running(tracedHops.take(1), contacting = "www.example.org", viaProxy = false),
                ),
            "traced" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Done(TraceResult(tracedHops, TraceStop.Destination).assess(engine), viaProxy = false),
                ),
            "traceStopped" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Done(
                        TraceResult(tracedHops.take(1), TraceStop.Failed(FailReason.OFFLINE)).assess(engine),
                        viaProxy = true,
                    ),
                ),
            "traceNoAnswer" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Done(
                        TraceResult(
                            listOf(tracedHops.first(), Hop("https://www.example.org/spring-recipes", null)),
                            TraceStop.Failed(FailReason.NAME_NOT_FOUND),
                        ).assess(engine),
                        viaProxy = false,
                    ),
                ),
        )

    private fun capture(
        name: String,
        state: CheckUiState,
        darkTheme: Boolean,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) = captureRoboImage("src/test/screenshots/check_$name.png", roborazziComposeOptions = options) {
        Screen(state, darkTheme, dynamicColor)
    }

    @Test
    fun everyState_light() = states().forEach { (name, state) -> capture("${name}_light", state, darkTheme = false) }

    @Test
    fun everyState_dark() = states().forEach { (name, state) -> capture("${name}_dark", state, darkTheme = true) }

    @Test
    @Config(sdk = [26])
    fun careful_fallbackApi26() =
        capture("careful_fallbackApi26", states().getValue("careful"), darkTheme = false, dynamicColor = true)

    @Test
    fun careful_fontScale2() =
        capture(
            "careful_fontScale2",
            states().getValue("careful"),
            darkTheme = false,
            options = RoborazziComposeOptions.Builder().fontScale(2f).build(),
        )

    @Test
    @Config(qualifiers = "w840dp-h1100dp-xhdpi")
    fun traced_tablet() = capture("traced_tablet", states().getValue("traced"), darkTheme = false)

    /** The cleaned rows, open, with their Put back buttons. */
    @Test
    fun careful_cleanedOpen_light() {
        compose.setContent { Screen(states().getValue("careful"), darkTheme = false, dynamicColor = false) }
        // A semantics click, not a touch: no ripple or pressed state, so the image never depends on timing.
        compose.onNodeWithText("Show").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/check_careful_cleanedOpen_light.png")
    }

    @Test
    fun tracerNote_light() =
        capture(
            "tracerNote_light",
            states().getValue("looksOkay").copy(input = shortLink, result = checked(shortLink), showTracerNote = true),
            darkTheme = false,
        )
}

@Composable
private fun Screen(
    state: CheckUiState,
    darkTheme: Boolean,
    dynamicColor: Boolean,
) = UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
    CheckScreen(state, onEvent = {}, onOpenSettings = {}, onOpenLink = { true })
}
