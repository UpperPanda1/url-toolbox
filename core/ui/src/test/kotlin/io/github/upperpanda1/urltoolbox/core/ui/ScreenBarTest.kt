package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ScreenBarTest {
    @get:Rule
    val compose = createComposeRule()

    /** With a screen reader people go from heading to heading; a screen starts with its title. */
    @Test
    fun title_isAHeading() {
        compose.setContent { UrlToolboxTheme(dynamicColor = false) { ScreenBar("Library") } }

        compose.onNodeWithText("Library").assert(isHeading())
    }

    @Test
    fun titleThatChanges_isAHeadingAndReadOut() {
        compose.setContent { UrlToolboxTheme(dynamicColor = false) { ScreenBar("3 selected", onClose = {}) } }

        val readOut = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNodeWithText("3 selected").assert(isHeading()).assert(readOut)
    }
}
