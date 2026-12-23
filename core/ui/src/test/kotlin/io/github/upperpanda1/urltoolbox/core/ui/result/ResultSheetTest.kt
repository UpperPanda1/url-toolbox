package io.github.upperpanda1.urltoolbox.core.ui.result

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class ResultSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(text: String) =
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                ResultSheet(PayloadParser.parse(text), null, ResultNavigation({ true }, {}, {}), onDismiss = {}) {}
            }
        }

    /** Android's Wi-Fi screen closes itself unless it was started for a result, and then nothing would happen. */
    @Test
    fun connect_startsAndroidsScreenForAResult_andSaysWhenItIsSaved() {
        show("WIFI:S:Cafe;T:WPA;P:12345678;;")

        compose.onNodeWithText("Connect").performClick()

        val started = shadowOf(compose.activity).nextStartedActivityForResult
        started.intent.action shouldBe Settings.ACTION_WIFI_ADD_NETWORKS
        (started.requestCode >= 0) shouldBe true
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(started.intent, Activity.RESULT_OK, Intent()) }
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("Network saved.").assertExists() }.isSuccess
        }
    }

    @Test
    fun noAppForIt_isSaidInTheSheet() {
        shadowOf(compose.activity.application).checkActivities(true)
        show("tel:+431234")

        compose.onNodeWithText("Dial").performClick()

        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("No app can do that.").assertExists() }.isSuccess
        }
    }

    /** Turned around by U+202E, the address would read as somebody else's. */
    @Test
    fun address_withHiddenCharacters_showsThem() {
        show("mailto:eno@\u202Eknab.example")

        compose.onNodeWithText("eno@U+202Eknab.example").assertIsDisplayed()
        revealHidden("Ada") shouldBe "Ada"
    }
}
