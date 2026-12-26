package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.floats.shouldBeGreaterThan
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Native graphics so text is really measured; the legacy mode lays everything out on one line. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class UrlTextTest {
    @get:Rule
    val compose = createComposeRule()

    private val longLink =
        "https://shop.example.co.uk/deals/summer/" + "very-long-path-segment/".repeat(12) + "?utm=1&ref=2"

    private fun show(
        url: String,
        domain: String?,
    ) = compose.setContent {
        UrlToolboxTheme(dynamicColor = false) { UrlText(url, domain, Modifier.width(300.dp)) }
    }

    @Test
    fun urlText_withDomain_isDescribedByItsDomain() {
        show("https://shop.example.co.uk/deal?id=1", "example.co.uk")

        compose.onNodeWithContentDescription("Link to example.co.uk").assertIsDisplayed()
    }

    @Test
    fun urlText_noDomain_isDescribedByTheWholeLink() {
        show("https://192.0.2.1/x", null)

        compose.onNodeWithContentDescription("https://192.0.2.1/x").assertIsDisplayed()
    }

    @Test
    fun urlText_readFullLinkAction_switchesToTheRealLink() {
        show("https://shop.example.co.uk/deal?id=1", "example.co.uk")

        val actions =
            compose
                .onNodeWithContentDescription("Link to example.co.uk")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.single { it.label == "Read full link" }.action() }

        // The real link, with none of the display's joiners or breaks.
        compose.onNodeWithContentDescription("https://shop.example.co.uk/deal?id=1").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        )
    }

    @Test
    fun urlText_shortLink_hasNoShowAll() {
        show("https://example.com/", "example.com")

        compose.onNodeWithText("Show all").assertDoesNotExist()
    }

    @Test
    fun urlText_longLink_showAllExpandsAndShowLessCollapses() {
        show(longLink, "example.co.uk")

        compose.onNodeWithText("Show all").performClick()
        compose.onNodeWithText("Show less").performClick()
        compose.onNodeWithText("Show all").assertIsDisplayed()
    }

    @Test
    fun urlText_domainBeyondTheFourthLine_showsInFull() {
        // An absurdly deep subdomain pushes the domain past line 4: it must never be cut off.
        val deep = "https://" + "a1b2c3d4e5.".repeat(20) + "example.com/x"
        show(deep, "example.com")

        val text = compose.onNodeWithContentDescription("Link to example.com").getUnclippedBoundsInRoot()
        // More than four lines of 22 sp.
        (text.bottom - text.top).value shouldBeGreaterThan 100f
        // It can't be folded without cutting the domain, so nothing offers to.
        compose.onNodeWithText("Show less").assertDoesNotExist()
        compose.onNodeWithText("Show all").assertDoesNotExist()
    }

    @Test
    fun verdictCard_verdictWord_isAnAnnouncedHeading() {
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) { VerdictCard(Verdict.SAFE, "https://example.com/", "example.com") }
        }

        compose
            .onNodeWithText("No warnings found")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithText("Goes to").assertDoesNotExist()
        compose.onNodeWithText("Safe").assertDoesNotExist()
    }
}
