package io.github.upperpanda1.urltoolbox.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class UrlToolboxShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun launch() = compose.setContent { Shell() }

    /** The shell with a stand-in Check tab, so these tests need no Hilt. */
    @Composable
    private fun Shell(checkRequests: Int = 0) =
        UrlToolboxTheme(dynamicColor = false) {
            UrlToolboxShell(checkRequests = checkRequests) { openSettings ->
                PlaceholderScreen(R.string.destination_check, testTag = "screen_Check", onOpenSettings = openSettings)
            }
        }

    private fun navItem(label: String) = compose.onNodeWithTag("nav_$label")

    @Test
    fun startDestination_isScan() {
        launch()

        navItem("Scan").assertIsSelected()
        compose.onNodeWithTag("screen_Scan").assertIsDisplayed()
    }

    @Test
    fun tapCheck_showsCheckPlaceholder() {
        launch()

        navItem("Check").performClick()

        navItem("Check").assertIsSelected()
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        compose.onNodeWithTag("screen_Scan").assertDoesNotExist()
    }

    @Test
    fun backFromOtherTab_returnsToScan() {
        launch()
        navItem("Make").performClick()
        compose.waitForIdle() // NavDisplay enables its back handler when it recomposes with two entries.

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        navItem("Scan").assertIsSelected()
        compose.onNodeWithTag("screen_Scan").assertIsDisplayed()
    }

    @Test
    fun settings_backReturnsToPreviousTab() {
        launch()
        navItem("Library").performClick()

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithTag("screen_Settings").assertIsDisplayed()
        navItem("Library").assertIsSelected()

        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithTag("screen_Library").assertIsDisplayed()
        compose.onNodeWithTag("screen_Settings").assertDoesNotExist()
    }

    @Test
    fun rotation_keepsSelectedTab() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Shell() }
        navItem("Make").performClick()

        restoration.emulateSavedInstanceStateRestore()

        navItem("Make").assertIsSelected()
        compose.onNodeWithTag("screen_Make").assertIsDisplayed()
    }

    @Test
    fun phoneWidth_showsNavigationBar() {
        launch()

        compose.onNodeWithTag("shell_bar").assertExists()
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp")
    fun wideWindow_showsNavigationRail() {
        launch()

        compose.onNodeWithTag("shell_rail").assertExists()
        compose.onNodeWithTag("shell_bar").assertDoesNotExist()
    }

    @Test
    fun fontScale2_labelsStayVisible() {
        RuntimeEnvironment.setFontScale(2f)
        launch()

        for (label in listOf("Scan", "Check", "Make", "Library")) {
            compose
                .onNode(hasText(label) and hasAnyAncestor(hasTestTag("nav_$label")), useUnmergedTree = true)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(1.dp)
        }
    }

    @Test
    fun checkRequest_switchesToCheck() {
        var requests by mutableIntStateOf(0)
        compose.setContent { Shell(requests) }
        navItem("Make").performClick()

        requests = 1

        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        navItem("Check").assertIsSelected()
    }

    @Test
    fun checkRequest_alreadyHandled_isNotRepeatedAfterRotation() {
        val restoration = StateRestorationTester(compose)
        var requests by mutableIntStateOf(1)
        restoration.setContent { Shell(requests) }
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        navItem("Make").performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("screen_Make").assertIsDisplayed()
    }
}
