package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

/** The words and the key of the card "Age of the site", state by state (ui-build-plan.md §16.3). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class CheckAgeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }
    private val events = mutableListOf<CheckEvent>()
    private var state by mutableStateOf(CheckUiState())
    private val zone = TimeZone.getDefault()

    @Before
    fun setUp() {
        initOkHttpForTests()
        // West of Greenwich, where a date taken for midnight UTC would show as the day before.
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                CheckScreen(state, events::add, {}, { true }, {}, {}, {}, {})
            }
        }
    }

    @After
    fun tearDown() = TimeZone.setDefault(zone)

    private fun show(
        answer: AgeAnswer? = null,
        asking: Boolean = false,
        link: String = "https://shop.example.net/pay",
    ) {
        val site = "example.net"
        val age = AgeUi(site, "register.example", site.takeIf { asking }, answer?.let { mapOf(site to it) }.orEmpty())
        state = CheckUiState(link, CheckResult.Checked(engine.inspectAll(link)), age = age)
        compose.waitForIdle()
    }

    private fun reads(vararg words: String) =
        words.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }

    private fun hasNot(vararg words: String) = words.forEach { compose.onNodeWithText(it).assertDoesNotExist() }

    private fun key() = compose.onNodeWithContentDescription("Look up age, asks register.example")

    @Test
    fun ready_namesWhoIsAsked_andWhatItLearns() {
        show()
        reads(
            "Age of the site",
            "Many scam sites are only days or weeks old.",
            "Asks register.example, the register for .net. It learns the name example.net, not the whole link.",
        )
        key().performScrollTo().performClick()
        events shouldContainExactly listOf(CheckEvent.AgeRequested("example.net"))
    }

    @Test
    fun asking_canBeCancelled() {
        show(asking = true)
        reads("Asking register.example\u2026")
        key().assertDoesNotExist()
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        events shouldContainExactly listOf(CheckEvent.AgeCancelled)
    }

    @Test
    fun registered_saysHowLongAgo_inWordsThatFit() {
        mapOf(
            0L to "Registered today, on January 2, 2027.",
            1L to "Registered yesterday, on January 1, 2027.",
            2L to "Registered 2 days ago, on December 31, 2026.",
            6L to "Registered 6 days ago, on December 27, 2026.",
            60L to "Registered 60 days ago, on November 3, 2026.",
            62L to "Registered 2 months ago, on November 1, 2026.",
            400L to "Registered 13 months ago, on November 28, 2025.",
            // Two years to the day, then a day less.
            731L to "Registered 2 years ago, on January 1, 2025.",
            729L to "Registered 23 months ago, on January 3, 2025.",
            11_464L to "Registered 31 years ago, on August 14, 1995.",
        ).forEach { (days, words) ->
            show(registered(days))
            reads(words)
            key().assertDoesNotExist()
        }
    }

    @Test
    fun aNewSite_saysWhyOnce_youngAndOldSitesSayWhatItMeans() {
        val young = "That is still young for a shop or a bank."
        val old = "Old sites can be broken into, so this alone doesn't make a link safe."
        show(registered(6))
        reads(
            "Careful",
            "This site is new",
            "example.net was registered less than a month ago. Honest sites are new once, too. " +
                "Go on only if you know who runs it.",
        )
        hasNot(young, old)
        show(registered(90))
        reads("Looks okay", young)
        hasNot("This site is new", old)
        show(registered(9_000))
        reads("Looks okay", old)
        hasNot("This site is new", young)
    }

    @Test
    fun withoutADate_itSaysSo_andAsksNoMore() {
        show(AgeAnswer.NotFound)
        reads("The register doesn't know example.net. It may be gone, or a page on somebody else's site.")
        key().assertDoesNotExist()
        show(AgeAnswer.NoDate)
        reads("The register doesn't say when example.net began.")
        key().assertDoesNotExist()
    }

    @Test
    fun whatWentWrong_isSaid_andCanBeTriedAgain() {
        mapOf(
            AgeAnswer.Refused to "register.example doesn't want to answer right now. Try again later.",
            AgeAnswer.ServiceDown to "register.example isn't working right now. Try again later.",
            AgeAnswer.Unreachable(timedOut = false) to "We couldn't reach register.example. Check your connection.",
            AgeAnswer.Unreachable(timedOut = true) to "register.example took too long to answer. Try again.",
        ).forEach { (answer, words) ->
            show(answer)
            reads("Looks okay", words)
            key().performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun noCard_forAShortLink_orWithoutARegister() {
        show(link = "https://bit.ly/3xYz")
        hasNot("Age of the site")
        show()
        state = state.copy(age = AgeUi("example.net", host = null))
        hasNot("Age of the site")
    }

    @Test
    fun folded_itIsOneLine() {
        show()
        compose.onNodeWithContentDescription("Hide Age of the site").performScrollTo().performClick()
        hasNot("Many scam sites are only days or weeks old.")
        compose.onNodeWithContentDescription("Show Age of the site").assertExists()
    }
}
