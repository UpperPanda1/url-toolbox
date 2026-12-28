package io.github.upperpanda1.urltoolbox.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf
import io.kotest.matchers.shouldBe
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

    private val checked = mutableListOf<String>()

    @Composable
    private fun Shell(arrival: Arrival = Arrival()) =
        UrlToolboxTheme(dynamicColor = false) {
            UrlToolboxShell(
                arrival = arrival,
                onCheckText = { checked += "${it.text} ${it.trace}" },
                screens = standInScreens(),
            )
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
    fun licences_backGoesThroughSettings_evenAfterARotation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Shell() }
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Licences").performClick()
        compose.onNodeWithTag("screen_Licences").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("screen_Licences").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("screen_Settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("screen_Scan").assertIsDisplayed()
    }

    @Test
    fun keysOpenedFromMake_areStillAboveMakeAloneAfterARotation() {
        val restoration = StateRestorationTester(compose)
        val make: @Composable (MakeHalf, ShellLinks) -> Unit = { _, links ->
            Button(onClick = links.openKeys, Modifier.testTag("screen_Make")) { Text("add a key") }
        }
        restoration.setContent {
            UrlToolboxTheme(dynamicColor = false) { UrlToolboxShell(screens = standInScreens(make = make)) }
        }
        navItem("Make").performClick()
        compose.onNodeWithText("add a key").performClick()
        compose.onNodeWithTag("screen_Keys").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("screen_Keys").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("screen_Make").assertIsDisplayed()
    }

    /** Trace on a scan's result: Check shows it, and Back returns to the scanner. */
    @Test
    fun aResultsTrace_opensCheck_andBackReturnsToTheScanner() {
        launch()

        compose.onNodeWithText("trace this").performClick()
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        navItem("Check").assertIsSelected()
        checked shouldBe listOf("https://bit.ly/x true")

        compose.waitForIdle()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("screen_Scan").assertIsDisplayed()
    }

    @Test
    fun emptyLibrary_opensTheScanner() {
        launch()
        navItem("Library").performClick()

        compose.onNodeWithText("scan a code").performClick()

        compose.onNodeWithTag("screen_Scan").assertIsDisplayed()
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
        var arrival by mutableStateOf(Arrival())
        compose.setContent { Shell(arrival) }
        navItem("Make").performClick()

        arrival = Arrival(1)

        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        navItem("Check").assertIsSelected()
    }

    @Test
    fun checkRequest_alreadyHandled_isNotRepeatedAfterRotation() {
        val restoration = StateRestorationTester(compose)
        var arrival by mutableStateOf(Arrival(1))
        restoration.setContent { Shell(arrival) }
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        navItem("Make").performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("screen_Make").assertIsDisplayed()
    }

    /** A Check tab that keeps one number in saved state and one in a ViewModel, like the real screen. */
    @Composable
    private fun CountingShell() =
        UrlToolboxTheme(dynamicColor = false) {
            val counting: @Composable (ShellLinks) -> Unit = {
                val model = viewModel { CountViewModel(createSavedStateHandle()) }
                var saved by rememberSaveable { mutableIntStateOf(0) }
                Button(onClick = {
                    saved++
                    model.add()
                }) { Text("saved $saved, kept ${model.kept}, restored ${model.count}") }
            }
            UrlToolboxShell(screens = standInScreens(check = counting))
        }

    @Test
    fun anotherTabAndBack_keepsTheCheckTabAsItWas() {
        compose.setContent { CountingShell() }
        navItem("Check").performClick()
        compose.onNodeWithText("saved 0, kept 0, restored 0").performClick()

        navItem("Library").performClick()
        compose.waitForIdle()
        navItem("Check").performClick()

        compose.onNodeWithText("saved 1, kept 1, restored 1").assertIsDisplayed()
    }

    @Test
    fun checkRequest_backLeavesTheAppInsteadOfOpeningScan() {
        compose.setContent { Shell(Arrival(1)) }
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        compose.waitForIdle()

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        compose.activity.isFinishing shouldBe true
    }

    /** "Shorten" on a result: the link goes to Make, and Back returns to the tab it came from, also after a restart. */
    @Test
    fun shorten_onAResult_opensMake_andBackReturns() {
        val restoration = StateRestorationTester(compose)
        val shortened = mutableListOf<String>()
        restoration.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                UrlToolboxShell(
                    onShortenLink = { shortened += it },
                    screens = standInScreens(library = { it.result.shorten("https://example.org/") }),
                )
            }
        }
        navItem("Library").performClick()
        compose.onNodeWithText("library action").performClick()

        compose.onNodeWithTag("screen_Make").assertIsDisplayed()
        shortened shouldBe listOf("https://example.org/")

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        navItem("Library").assertIsSelected()
    }

    /** A new short link's "Make QR code": the other half of the same tab. Back returns, also after a restart. */
    @Test
    fun makeCode_fromTheShortLinks_showsTheOtherHalf_andBackReturns() {
        val restoration = StateRestorationTester(compose)
        val handedOver = mutableListOf<String>()
        restoration.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                UrlToolboxShell(
                    onMakeCode = { handedOver += it },
                    screens =
                        standInScreens(make = { half, links ->
                            Column {
                                Text("half $half")
                                Button(onClick = { links.chooseHalf(MakeHalf.SHORT_LINK) }) { Text("short links") }
                                Button(onClick = { links.result.makeCode("https://spoo.me/x") }) { Text("code") }
                            }
                        }),
                )
            }
        }
        navItem("Make").performClick()
        compose.onNodeWithText("half QR_CODE").assertIsDisplayed()
        compose.onNodeWithText("short links").performClick()
        compose.onNodeWithText("half SHORT_LINK").assertIsDisplayed()

        compose.onNodeWithText("code").performClick()
        compose.onNodeWithText("half QR_CODE").assertIsDisplayed()
        handedOver shouldBe listOf("https://spoo.me/x")

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        compose.onNodeWithText("half SHORT_LINK").assertIsDisplayed()
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        navItem("Scan").assertIsSelected()
    }
}

class CountViewModel(
    private val state: SavedStateHandle,
) : ViewModel() {
    var kept by mutableIntStateOf(0)
        private set
    val count: Int get() = state["count"] ?: 0

    fun add() {
        state["count"] = count + 1
        kept++
    }
}
