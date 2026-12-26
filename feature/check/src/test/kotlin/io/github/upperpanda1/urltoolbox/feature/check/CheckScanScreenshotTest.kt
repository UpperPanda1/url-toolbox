package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone

/** The card VirusTotal in every state with a picture of its own (ui-build-plan.md §11.7), each opened when recorded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xhdpi")
class CheckScanScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }
    private val zone = TimeZone.getDefault()

    @Before
    fun setUp() {
        initOkHttpForTests()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dhaka"))
    }

    @After
    fun tearDown() = TimeZone.setDefault(zone)

    private fun state(
        scan: ScanUi,
        link: String = LINK,
    ) = CheckUiState(link, CheckResult.Checked(engine.inspectAll(link)), scan = scan)

    private fun at(
        step: ScanStep,
        link: String = LINK,
    ) = state(
        ScanUi(true, Asked(link, step, ((step as? ScanStep.Answered)?.answer as? ScanAnswer.Report)?.report)),
        link,
    )

    private fun answered(
        answer: ScanAnswer,
        link: String = LINK,
    ) = at(ScanStep.Answered(answer), link)

    private val traced by lazy {
        val hops = listOf(Hop("https://bit.ly/3xYz", 301, LeftBy.REDIRECT), Hop("https://www.example.org/deal", 200))
        TraceState.Done(TraceResult(hops, TraceStop.Destination).assess(engine), viaProxy = false)
    }

    private val states by lazy {
        mapOf(
            "noKey" to state(ScanUi(hasKey = false)),
            "ready" to state(ScanUi(hasKey = true)),
            "shortLink" to state(ScanUi(hasKey = true), "https://bit.ly/3xYz"),
            "asking" to at(ScanStep.Asking),
            "running" to at(ScanStep.Scanning),
            "danger" to answered(report(5, 2), PARCEL),
            "one" to answered(report(1), PARCEL),
            "few" to answered(report(1, 2), PARCEL),
            "shortLinkFlagged" to
                state(ScanUi(true, foundReport = report(7).report), "https://bit.ly/3xYz").copy(trace = traced),
            "none" to answered(report(0)),
            "noReport" to answered(ScanAnswer.NoReport),
            "notReady" to at(ScanStep.NotReady),
            "minute" to state(ScanUi(true, rest = ScanRest(Instant.parse("2026-12-26T10:01:00Z"), today = false))),
            "day" to state(ScanUi(true, rest = ScanRest(Instant.parse("2026-12-27T00:00:00Z"), today = true))),
            "keyRefused" to answered(ScanAnswer.KeyRefused),
            "keyUnreadable" to at(ScanStep.KeyUnreadable),
            "linkRefused" to answered(ScanAnswer.LinkRefused),
            "offline" to answered(ScanAnswer.Unreachable(timedOut = false)),
        )
    }

    private fun capture(
        name: String,
        state: String,
        darkTheme: Boolean = false,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) = captureRoboImage("src/test/screenshots/check_scan_$name.png", roborazziComposeOptions = options) {
        Screen(states.getValue(state), darkTheme, dynamicColor)
    }

    @Test
    fun everyState_light() = states.keys.forEach { capture("${it}_light", it) }

    @Test
    fun everyState_dark() = states.keys.forEach { capture("${it}_dark", it, darkTheme = true) }

    @Test
    @Config(sdk = [26])
    fun ready_android8() = capture("ready_android8", "ready", dynamicColor = true)

    @Test
    fun danger_wallpaper() = capture("danger_wallpaper_dark", "danger", darkTheme = true, dynamicColor = true)

    @Test
    @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun fontScale2() {
        val options = RoborazziComposeOptions.Builder().fontScale(2f).build()
        for (state in listOf("ready", "danger", "day")) capture("${state}_fontScale2", state, options = options)
    }

    @Test
    @Config(qualifiers = "w360dp-h891dp-xhdpi")
    fun small() = listOf("ready", "danger").forEach { capture("${it}_small", it) }

    @Test
    @Config(qualifiers = "w840dp-h900dp-xhdpi")
    fun tablet() = capture("danger_tablet", "danger")

    @Test
    fun noKey_opened() {
        compose.setContent { Screen(states.getValue("noKey"), darkTheme = false, dynamicColor = false) }
        compose
            .onNodeWithContentDescription("Show VirusTotal")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/check_scan_noKeyOpened_light.png")
    }
}

private const val LINK = "https://shop.example.co.uk/deal?id=1"
private const val PARCEL = "https://parcel-desk.example.net/pay"
