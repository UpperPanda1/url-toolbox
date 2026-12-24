package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.initOkHttpForTests
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h1400dp")
class ShortLinkAnswerTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private val actions = LinkActions({ done += "open $it" }, { done += "copy $it" }, { done += "share $it" })

    @Before
    fun setUp() = initOkHttpForTests()

    private fun show(
        destination: String,
        fontScale: Float = 1f,
    ) {
        val inspection = UrlEngineFactory.create().inspectUrl(destination)
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ShortLinkAnswer(
                            "https://spoo.me/x7Kq2a",
                            destination,
                            inspection,
                            actions,
                            { done += "code $it" },
                        )
                    }
                }
            }
        }
    }

    /** Every button is about the short link, not the long one. */
    @Test
    fun buttons_useTheShortLink() {
        show("https://www.example.org/lemon")

        for (button in listOf("Copy", "Share", "Open", "Make QR code")) compose.onNodeWithText(button).performClick()

        done shouldContainExactly listOf("copy", "share", "open", "code").map { "$it https://spoo.me/x7Kq2a" }
        compose.onNodeWithText("Can't tell yet").assertDoesNotExist()
        compose.onNodeWithText("Why").assertDoesNotExist()
    }

    @Test
    fun aWorryingDestination_saysWhy() {
        show("https://paypa1.com/login")

        compose.onNodeWithText("Open anyway").assertIsDisplayed()
        compose.onNodeWithText("Looks like paypal.com").assertIsDisplayed()
    }

    /** Beside its label a big link has room for ten letters or so, and even its domain would be broken up. */
    @Test
    fun bigFont_putsTheLinkBelowItsLabel() {
        show("https://www.example.org/spring-recipes/lemon", fontScale = 2f)

        val label = compose.onNodeWithText("Goes to", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val link =
            compose
                .onNodeWithContentDescription(
                    "Link to example.org",
                    useUnmergedTree = true,
                ).getUnclippedBoundsInRoot()
        link.left shouldBe label.left
        (link.top >= label.bottom) shouldBe true
    }

    @Test
    fun longLink_canBeShownWhole() {
        show("https://www.example.org/" + "spring-recipes/".repeat(20))

        compose.onNodeWithText("Show all").assertIsDisplayed().performClick()
        compose.onNodeWithText("Show less").assertIsDisplayed()
    }
}
