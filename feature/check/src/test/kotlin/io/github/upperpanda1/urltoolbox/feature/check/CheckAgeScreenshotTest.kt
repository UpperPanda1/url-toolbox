package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.screenshots.recordScreen
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The card "Age of the site" in every state (ui-build-plan.md §16.3), each opened when recorded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xhdpi")
class CheckAgeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = initOkHttpForTests()

    private fun state(
        answer: AgeAnswer? = null,
        asking: Boolean = false,
        link: String = "https://parcel-desk.example.net/pay",
    ) = CheckUiState(
        link,
        CheckResult.Checked(engine.inspectAll(link)),
        age =
            AgeUi(
                SITE,
                "rdap.verisign.com",
                SITE.takeIf { asking },
                answer?.let { mapOf(SITE to it) }.orEmpty(),
            ),
        // As most people will see it: without a key for VirusTotal.
        scan = ScanUi(hasKey = false),
    )

    private val states by lazy {
        mapOf(
            "ready" to state(),
            "asking" to state(asking = true),
            "new" to state(registered(6)),
            "newWithAName" to state(registered(6), link = "https://paypal-login.example.net/"),
            "young" to state(registered(90)),
            "old" to state(registered(11_464)),
            "notFound" to state(AgeAnswer.NotFound),
            "noDate" to state(AgeAnswer.NoDate),
            "refused" to state(AgeAnswer.Refused),
            "offline" to state(AgeAnswer.Unreachable(timedOut = false)),
        )
    }

    private fun capture(
        name: String,
        state: String,
        darkTheme: Boolean = false,
        dynamicColor: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) = recordScreen("src/test/screenshots/check_age_$name.png", options = options) {
        Screen(states.getValue(state), darkTheme, dynamicColor)
    }

    @Test
    fun everyState_light() = states.keys.forEach { capture("${it}_light", it) }

    @Test
    fun everyState_dark() = states.keys.forEach { capture("${it}_dark", it, darkTheme = true) }

    @Test
    fun new_wallpaper() = capture("new_wallpaper_dark", "new", darkTheme = true, dynamicColor = true)

    @Test
    @Config(sdk = [26])
    fun ready_android8() = capture("ready_android8", "ready", dynamicColor = true)

    @Test
    @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun fontScale2() {
        val options = RoborazziComposeOptions.Builder().fontScale(2f).build()
        for (state in listOf("ready", "new", "refused")) capture("${state}_fontScale2", state, options = options)
    }

    @Test
    @Config(qualifiers = "w360dp-h891dp-xhdpi")
    fun small() = listOf("ready", "new").forEach { capture("${it}_small", it) }

    @Test
    @Config(qualifiers = "w840dp-h900dp-xhdpi")
    fun tablet() = capture("new_tablet", "new")

    private companion object {
        const val SITE = "example.net"
    }
}
