package io.github.upperpanda1.urltoolbox.feature.library

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.BarcodeEncoder
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class OpenedAgainTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun card(text: String) = item(text).copy(format = BarcodeFormat.CODE_128)

    private fun opened(item: SavedItem): OpenItem {
        val payload = PayloadParser.parse(item.content, BarcodeFormat.CODE_128)
        val barcode = BarcodeEncoder.encode(item.content, BarcodeFormat.CODE_128)
        return OpenItem(item, CodeReading(payload, inspection = null, barcode), made = null)
    }

    private var open by mutableStateOf<OpenItem?>(null)

    /** The same content in the same place, or nothing would be restored to it. */
    private fun ActivityScenario<ComponentActivity>.show() =
        onActivity {
            it.setContent {
                UrlToolboxTheme(dynamicColor = false) {
                    LibraryScreen(
                        LibraryUiState(ready = true, open = open),
                        onEvent = {},
                        onOpenSettings = {},
                        onScan = {},
                        ResultNavigation({ true }, {}, {}, {}),
                        organise = {},
                    )
                }
            }
        }

    /**
     * The app doesn't remember which item was open, but Android does that something filled the screen. With a real
     * activity, because a sheet is a window of its own, which Compose's tester for this doesn't restore.
     */
    @Test
    fun afterAndroidEndedTheApp_theNextBarcodeDoesNotFillTheScreenByItself() {
        ActivityScenario.launch(ComponentActivity::class.java).use { activity ->
            open = opened(card("Member 0042"))
            activity.show()
            compose.onNodeWithText("Show barcode").performScrollTo().performClick()
            compose.onNodeWithTag("code_full_screen").assertIsDisplayed()

            // As a new process has it: nothing is open until the next tap.
            activity.moveToState(Lifecycle.State.CREATED)
            open = null
            activity.recreate()
            activity.moveToState(Lifecycle.State.RESUMED)
            activity.show()
            compose.waitForIdle()
            open = opened(card("Locker 17"))
            compose.waitForIdle()

            compose.onNodeWithText("Show barcode").assertExists()
            compose.onNodeWithTag("code_full_screen").assertDoesNotExist()
        }
    }
}
