package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.ui.WordTabs
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.Locale
import java.util.TimeZone

/** Every state in ui-build-plan.md §6.4, from the real engine; each picture is opened and compared with the mock. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class ShortenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() {
        initOkHttpForTests()
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun ready(
        text: String = LEMON,
        service: ShortenerId = ShortenerId.SPOO_ME,
    ) = ShortenUiState(text, firstLinkIn(text, engine.inspectAll(text)), service)

    private fun problem(
        outcome: ShortenOutcome,
        service: ShortenerId = ShortenerId.IS_GD,
    ) = ready(service = service).copy(step = ShortenStep.Form(Problem.Answer(outcome)))

    private fun done(
        saved: Boolean = true,
        before: Boolean = false,
        text: String = LEMON,
    ): ShortenUiState {
        val state = ready(text)
        val link = NewShortLink(ShortenerId.SPOO_ME, "https://spoo.me/x7Kq2a", text, null, null)
        val item =
            SavedItem(
                1,
                ItemKind.SHORT_LINK,
                link.shortUrl,
                ContentType.URL,
                null,
                null,
                null,
                ItemSource.SHORTENER,
                1,
                0,
                0,
            )
        return state.copy(step = ShortenStep.Done(ShortenResult.Made(link, item.takeIf { saved }, before)))
    }

    private fun handedOff(
        text: String = "",
        returned: Returned = Returned.Nothing,
    ) = ready(service = ShortenerId.SMARTLNKS).copy(step = ShortenStep.HandedOff(text, returned))

    private fun states() =
        mapOf(
            "empty" to ShortenUiState(),
            "noLink" to ready("hello there"),
            "ready" to ready(),
            "cleaned" to ready("https://shop.example.com/sale?utm_source=mail&utm_campaign=xmas", ShortenerId.IS_GD),
            "tinyurl" to ready(service = ShortenerId.TINYURL),
            "careful" to ready("http://shop.example.com:8080/cart"),
            "danger" to ready("https://paypa1.com/login"),
            "alreadyShort" to ready("https://bit.ly/3xYz"),
            "homeNetwork" to ready("http://192.168.1.1/setup"),
            "notWeb" to ready("mailto:ada@example.com"),
            "tooLong" to ready("https://example.org/" + "a".repeat(5_000), ShortenerId.IS_GD),
            "sending" to ready().copy(step = ShortenStep.Sending(ShortenerId.SPOO_ME)),
            "endingTaken" to problem(ShortenOutcome.EndingUnavailable).copy(ending = "lemon_tart"),
            "endingWrong" to ready(service = ShortenerId.IS_GD).copy(ending = "abc"),
            "refused" to problem(ShortenOutcome.LinkRefused("This URL is on our\u202E blocklist.")),
            "resting" to
                ready(service = ShortenerId.IS_GD).copy(restsUntil = Instant.parse("2026-12-23T14:31:20Z")),
            "down" to problem(ShortenOutcome.ServiceDown),
            "offline" to problem(ShortenOutcome.Unreachable(timedOut = false)),
            "timedOut" to problem(ShortenOutcome.Unreachable(timedOut = true)),
            "needsKey" to ready(service = ShortenerId.T_LY),
            "withKey" to ready(service = ShortenerId.TINYURL).copy(keys = KeyOwner.entries.toSet()),
            "keyRefused" to problem(ShortenOutcome.KeyRefused, ShortenerId.T_LY).copy(keys = setOf(KeyOwner.T_LY)),
            "keyUnreadable" to
                ready(service = ShortenerId.TINYURL).copy(
                    keys = setOf(KeyOwner.TINYURL),
                    step = ShortenStep.Form(Problem.KeyUnreadable),
                ),
            "website" to ready(service = ShortenerId.SMARTLNKS),
            "websiteCareful" to ready("http://shop.example.com:8080/cart", ShortenerId.SMARTLNKS),
            "handedOff" to handedOff(),
            "handedOffLong" to handedOff(LEMON, Returned.LongLink),
            "handedOffBack" to handedOff("https://smartlnks.com/x7K", Returned.ShortLink("https://smartlnks.com/x7K")),
            "doneWithKey" to
                done().let { state ->
                    state.copy(step = ShortenStep.Done((state.step as ShortenStep.Done).made.copy(withKey = true)))
                },
            "note" to ready().copy(noteFor = ShortenerId.SPOO_ME),
            "done" to done(),
            "doneBefore" to done(before = true),
            "doneNotSaved" to done(saved = false),
            "doneCareful" to done(text = "http://shop.example.com:8080/cart"),
        )

    private fun capture(
        name: String,
        state: ShortenUiState,
        darkTheme: Boolean,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) = captureRoboImage("src/test/screenshots/shorten_$name.png", roborazziComposeOptions = options) {
        Screen(state, darkTheme, dynamicColor)
    }

    @Test
    fun everyState_light() = states().forEach { (name, state) -> capture("${name}_light", state, darkTheme = false) }

    @Test
    fun everyState_dark() = states().forEach { (name, state) -> capture("${name}_dark", state, darkTheme = true) }

    @Test
    fun wallpaperColours_dark() = capture("wallpaper_dark", done(), darkTheme = true, dynamicColor = true)

    @Test
    @Config(sdk = [26])
    fun ready_android8() = capture("ready_android8", ready(), darkTheme = false, dynamicColor = true)

    @Test
    @Config(qualifiers = "w840dp-h800dp-xhdpi")
    fun ready_tablet() = capture("ready_tablet", ready(), darkTheme = false)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun careful_smallPhone() = capture("careful_smallPhone", states().getValue("careful"), darkTheme = false)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun done_smallPhone() = capture("done_smallPhone", states().getValue("doneCareful"), darkTheme = false)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun ready_fontScale2() = capture("ready_fontScale2", ready(), darkTheme = false, options = fontScale2)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun done_fontScale2() = capture("done_fontScale2", done(), darkTheme = false, options = fontScale2)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun handedOff_fontScale2() =
        capture("handedOff_fontScale2", states().getValue("handedOffLong"), darkTheme = false, options = fontScale2)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun keyRefused_smallPhone() = capture("keyRefused_smallPhone", states().getValue("keyRefused"), darkTheme = false)

    @Test
    fun open_light() = captureOpen("open_light", darkTheme = false)

    @Test
    fun open_dark() = captureOpen("open_dark", darkTheme = true)

    /** Both cards open. A semantics click, not a touch: no ripple, so the picture never depends on timing. */
    private fun captureOpen(
        name: String,
        darkTheme: Boolean,
    ) {
        val state = ready(service = ShortenerId.IS_GD).copy(ending = "lemon_tart")
        compose.setContent { Screen(state, darkTheme, dynamicColor = false) }
        for (card in listOf("Service", "Custom ending")) {
            compose.onNodeWithContentDescription("Show $card").performSemanticsAction(SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/shorten_$name.png")
    }

    private companion object {
        const val LEMON = "https://www.example.org/spring-recipes/lemon"
        val fontScale2 = RoborazziComposeOptions.Builder().fontScale(2f).build()
    }
}

@Composable
private fun Screen(
    state: ShortenUiState,
    darkTheme: Boolean,
    dynamicColor: Boolean,
) = UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
    ShortenScreen(
        state,
        onEvent = {},
        onOpenSettings = {},
        onOpenKeys = {},
        ResultNavigation({ true }, {}, {}, {}),
        // The words as :app shows them.
        header = { WordTabs(listOf("QR code", "Short link"), chosen = 1) {} },
    )
}
