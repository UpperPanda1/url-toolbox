package io.github.upperpanda1.urltoolbox.core.ui

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One dp is one pixel here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-mdpi")
class ScreenColumnTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /**
     * A screen as in the app, with the tabs below it, and a keyboard of [keyboard] over both. It is announced to the
     * window's own view, as Android does; Compose's stand-in for tests doesn't reach the rulers.
     */
    private fun show(keyboard: Int) {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    ScreenColumn(PaddingValues()) {
                        repeat(8) { Box(Modifier.size(100.dp)) }
                        Box(Modifier.size(56.dp).testTag("last"))
                    }
                }
                Box(Modifier.fillMaxWidth().height(80.dp))
            }
        }
        compose.waitForIdle()
        val ime = WindowInsetsCompat.Type.ime()
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(ime, Insets.of(0, 0, 0, keyboard))
                .setVisible(ime, keyboard > 0)
                .build()
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById(android.R.id.content), insets)
        }
    }

    private fun lastAfterScrolling() =
        compose
            .onNodeWithTag("last")
            .performScrollTo()
            .getUnclippedBoundsInRoot()
            .bottom

    /** The last field of a long form, or it would be typed in blindly. */
    @Test
    fun withTheKeyboardOpen_everythingCanBeScrolledAboveIt() {
        show(keyboard = 300)

        lastAfterScrolling() shouldBeLessThanOrEqualTo 500.dp
        // And no empty band the size of the tabs, which the keyboard covers anyway.
        lastAfterScrolling() shouldBeGreaterThan 450.dp
    }

    @Test
    fun withoutAKeyboard_theColumnGoesDownToTheTabs() {
        show(keyboard = 0)

        lastAfterScrolling() shouldBeLessThanOrEqualTo 720.dp
        lastAfterScrolling() shouldBeGreaterThan 670.dp
    }
}
