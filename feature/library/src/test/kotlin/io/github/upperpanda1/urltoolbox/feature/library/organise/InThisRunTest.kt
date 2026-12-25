package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class InThisRunTest {
    @get:Rule
    val compose = createComposeRule()

    private val restoration = StateRestorationTester(compose)
    private var run = 1L

    @Composable
    private fun Dialog() {
        var open by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { open = true }) { Text(if (open) "open" else "closed") }
    }

    private fun openAndRestore(change: () -> Unit) {
        restoration.setContent { InThisRun("item", run) { Dialog() } }
        compose.onNodeWithText("closed").performClick()
        compose.onNodeWithText("open").assertIsDisplayed()
        change()
        restoration.emulateSavedInstanceStateRestore()
    }

    @Test
    fun turningThePhone_keepsADialogOpen() {
        openAndRestore {}
        compose.onNodeWithText("open").assertIsDisplayed()
    }

    /** Or it would open by itself, over whatever item is looked at next, with what was typed for another. */
    @Test
    fun afterAndroidEndedTheApp_itIsClosed() {
        openAndRestore { run = 2L }
        compose.onNodeWithText("closed").assertIsDisplayed()
    }
}
