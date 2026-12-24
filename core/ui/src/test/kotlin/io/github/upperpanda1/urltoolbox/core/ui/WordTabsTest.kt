package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp")
class WordTabsTest {
    @get:Rule
    val compose = createComposeRule()

    /** As small as the tabs' marker to the eye, big enough for a finger, and a tab to TalkBack. */
    @Test
    fun words_areSmallToTheEye_andFullSizeToTheTouch() {
        var chosen by mutableIntStateOf(0)
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                WordTabs(listOf("QR code", "Short link"), chosen, onChoose = { chosen = it })
            }
        }

        for (word in listOf("QR code", "Short link")) {
            compose
                .onNodeWithText(word)
                .assertHeightIsEqualTo(32.dp)
                .assertTouchHeightIsEqualTo(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        }
        compose.onNodeWithText("QR code").assertIsSelected()
        compose.onNodeWithText("Short link").assertIsNotSelected().performClick()
        compose.onNodeWithText("Short link").assertIsSelected()
        compose.onNodeWithText("QR code").assertIsNotSelected()
    }
}
