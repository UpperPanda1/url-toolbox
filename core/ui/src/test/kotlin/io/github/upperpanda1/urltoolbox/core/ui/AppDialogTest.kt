package io.github.upperpanda1.urltoolbox.core.ui

import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class AppDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private fun isSecure() =
        ShadowDialog
            .getLatestDialog()
            .window!!
            .attributes.flags and FLAG_SECURE != 0

    @Test
    fun aSecretDialog_isKeptOutOfScreenshots() {
        compose.setContent { AppDialog("Key", "Save", {}, {}, secret = true) { Text("inside") } }
        compose.onNodeWithText("inside").assertExists()

        isSecure() shouldBe true
    }

    @Test
    fun anOrdinaryDialog_isNot_andItsButtonCanBeGone() {
        compose.setContent { AppDialog("Name", "Save", {}, {}, canAct = false) { Text("inside") } }
        compose.onNodeWithText("Cancel").assertExists()
        compose.onNodeWithText("Save").assertDoesNotExist()

        isSecure() shouldBe false
    }

    /** What is drawn, not what is typed: tests and autofill can always read that. */
    private fun drawn() =
        compose
            .onNodeWithTag("secret")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text

    @Test
    fun aSecret_isDots_untilShown_andDotsAgainWhenLeft() {
        compose.setContent {
            Column {
                SecretField("lemon", {}, "Key", Modifier.testTag("secret")) {}
                TextField("", {}, Modifier.testTag("elsewhere"))
            }
        }
        drawn() shouldBe "\u2022".repeat(5)
        compose.onNodeWithTag("secret").performClick()
        compose.onNodeWithContentDescription("Show Key").performClick()
        drawn() shouldBe "lemon"
        compose.onNodeWithTag("elsewhere").performClick()
        drawn() shouldBe "\u2022".repeat(5)
    }
}
