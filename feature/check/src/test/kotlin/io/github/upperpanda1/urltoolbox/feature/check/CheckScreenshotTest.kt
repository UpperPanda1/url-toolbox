package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.screenshots.recordScreen
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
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

    private fun checked(
        text: String,
        selected: Int = 0,
    ) = CheckResult.Checked(engine.inspectAll(text), selected)

    private val shortLink = "https://bit.ly/3xYz?utm_source=newsletter"
    private val tracedHops =
        listOf(
            Hop("https://bit.ly/3xYz", 301, LeftBy.REDIRECT),
            Hop("https://www.example.org/spring-recipes", 200),
        )

    private fun states() = offlineStates() + traceStates() + goneStates()

    private fun offlineStates() =
        mapOf(
            "empty" to CheckUiState(),
            "looksOkay" to
                CheckUiState("https://shop.example.co.uk/deal?id=1", checked("https://shop.example.co.uk/deal?id=1")),
            "careful" to
                CheckUiState(
                    "http://shop.example.com:8080/cart?utm_source=mail&utm_campaign=sale&fbclid=abc",
                    checked("http://shop.example.com:8080/cart?utm_source=mail&utm_campaign=sale&fbclid=abc"),
                ),
            "cantTell" to CheckUiState(shortLink, checked(shortLink)),
            "severalLinks" to CheckUiState(SEVERAL, checked(SEVERAL)),
            "homeNetwork" to CheckUiState("http://192.168.1.1/", checked("http://192.168.1.1/")),
            "unwrapped" to CheckUiState(WRAPPED, checked(WRAPPED)),
            "danger" to CheckUiState("https://paypa1.com/signin", checked("https://paypa1.com/signin")),
            "notWeb" to CheckUiState("mailto:hello@example.com", checked("mailto:hello@example.com")),
            "saved" to
                CheckUiState(
                    "https://shop.example.co.uk/deal?id=1",
                    checked("https://shop.example.co.uk/deal?id=1"),
                    kept = KeptState("https://shop.example.co.uk/deal?id=1", itemId = 1),
                ),
        )

    /** A page that answers that it is gone. */
    private fun goneStates() =
        mapOf(
            "traceGone" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Done(
                        TraceResult(
                            listOf(tracedHops.first(), Hop("https://www.example.org/spring-recipes", 404)),
                            TraceStop.ServerAnswered(404),
                        ).assess(engine),
                        viaProxy = false,
                    ),
                ),
        )

    private fun traceStates() =
        mapOf(
            "tracing" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Running(
                        listOf(HopOnTheWay(tracedHops.first(), "bit.ly")),
                        contacting = "www.example.org",
                        viaProxy = false,
                    ),
                ),
            "traced" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Done(TraceResult(tracedHops, TraceStop.Destination).assess(engine), viaProxy = false),
                ),
            "traceHidden" to
                CheckUiState(
                    shortLink,
                    checked(shortLink),
                    TraceState.Done(
                        TraceResult(
                            listOf(tracedHops.first(), Hop("https://www.example.org/go", 200)),
                            TraceStop.ScriptRedirect,
                        ).assess(engine),
                        viaProxy = false,
                    ),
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
    ) = recordScreen("src/test/screenshots/check_$name.png", options = options) {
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
    @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun traceGone_fontScale2() =
        capture(
            "traceGone_fontScale2",
            states().getValue("traceGone"),
            darkTheme = false,
            options = RoborazziComposeOptions.Builder().fontScale(2f).build(),
        )

    @Test
    @Config(qualifiers = "w840dp-h1100dp-xhdpi")
    fun traced_tablet() = capture("traced_tablet", states().getValue("traced"), darkTheme = false)

    /** Android's own default colours, which are blue: keys, Linky and cards must follow them. */
    @Test
    fun wallpaperColours_light() =
        capture("wallpaper_light", states().getValue("cantTell"), darkTheme = false, dynamicColor = true)

    @Test
    fun wallpaperColours_dark() =
        capture("wallpaper_dark", states().getValue("cantTell"), darkTheme = true, dynamicColor = true)

    /** Both sections folded to their titles. */
    @Test
    fun careful_folded_light() {
        compose.setContent { Screen(states().getValue("careful"), darkTheme = false, dynamicColor = false) }
        // A semantics click, not a touch: no ripple or pressed state, so the image never depends on timing.
        for (section in listOf("Cleaned (3 removed)", "Where it goes")) {
            compose
                .onNodeWithContentDescription(
                    "Hide $section",
                ).performScrollTo()
                .performSemanticsAction(SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        compose.onRoot().recordScreen("src/test/screenshots/check_careful_folded_light.png")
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
internal fun Screen(
    state: CheckUiState,
    darkTheme: Boolean,
    dynamicColor: Boolean,
) = UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
    CheckScreen(
        // As the app has it: whether the link is in the Library is known at once, and mostly it isn't.
        if (state.kept.link == null) state.copy(kept = KeptState(state.answer()?.toKeep?.link)) else state,
        onEvent = {},
        onOpenSettings = {},
        onOpenLink = { true },
        onShorten = {},
        onMakeCode = {},
        onOpenKeys = {},
        // The Library's card, folded, as its own tests show it.
        organise = { FoldCard("Organise", expanded = false, onToggle = {}) {} },
    )
}

private const val SEVERAL =
    "Your parcel: https://www.example.com/track?id=7 or https://usps.com-trackgst.top/us or http://example.org"
private const val WRAPPED = "https://l.facebook.com/l.php?u=https%3A%2F%2Fexample.org%2Frecipes%3Futm_source%3Dfb"
