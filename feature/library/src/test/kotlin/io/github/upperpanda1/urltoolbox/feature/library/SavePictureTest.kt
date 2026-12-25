package io.github.upperpanda1.urltoolbox.feature.library

import android.content.Context
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.testing.scannedText
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class SavePictureTest {
    @get:Rule
    val compose = createComposeRule()

    /** Android's window for choosing a place, which answers when told to. */
    private inner class Places :
        ActivityResultRegistry(),
        ActivityResultRegistryOwner {
        private var request = 0
        override val activityResultRegistry get() = this

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            request = requestCode
        }

        fun choose(place: Uri) {
            compose.runOnUiThread { dispatchResult(request, place) }
        }
    }

    /** Android ended the app while a place was being chosen: the sheet is gone, but the new file wants filling. */
    @Test
    fun thePictureIsWritten_evenIfTheSheetIsGone() {
        val text = "Table 12"
        val payload = PayloadParser.parse(text)
        val item = madeCode(text, ContentType.TEXT)
        var state by mutableStateOf(
            LibraryUiState(
                ready = true,
                open = OpenItem(item, CodeReading(payload, null), MadeCode.of(text, payload, null)),
            ),
        )
        val places = Places()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides places) {
                UrlToolboxTheme(dynamicColor = false) {
                    LibraryScreen(state, {}, {}, {}, ResultNavigation({ true }, {}, {}, {}))
                }
            }
        }
        val file = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "chosen.png")
        file.createNewFile()
        compose.onNodeWithText("Save picture").performScrollTo().performClick()

        state = state.copy(open = null)
        restoration.emulateSavedInstanceStateRestore()
        places.choose(Uri.fromFile(file))

        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("Picture saved.").assertExists() }.isSuccess
        }
        scannedText(file) shouldBe text
    }
}
