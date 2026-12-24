package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h1100dp")
class CodeFormRestartTest {
    @get:Rule
    val compose = createComposeRule()

    /** The rest of a password typed after turning the phone must not land, readable, in the network's name. */
    @Test
    fun turnedWhileTypingThePassword_theFormIsOpenAndNoOtherFieldIsTypedIn() {
        var forms by mutableStateOf(CodeForms().with(FormField.NETWORK, "Cafe Pixel"))
        val restart = StateRestorationTester(compose)
        restart.setContent {
            CodeFormInput(CodeKind.WIFI, forms, folded = "Wi-Fi") {
                if (it is MakeCodeEvent.FieldChanged) forms = forms.with(it.field, it.text)
            }
        }
        compose.onNodeWithTag("link_input_folded").performClick()
        compose.onNodeWithTag("field_NETWORK").assertIsFocused()
        compose.onNodeWithTag("field_PASSWORD").performTextInput("lemon")

        restart.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("field_NETWORK").assertIsNotFocused()
    }
}
