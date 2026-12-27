package io.github.upperpanda1.urltoolbox.core.screenshots

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.roborazziSystemPropertyTaskType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Each way to take a picture also looks at it; like the pictures, only while Roborazzi records or verifies. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w100dp-h100dp-mdpi")
@OptIn(ExperimentalRoborazziApi::class)
class RecordScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun onlyWithPictures() = assumeTrue(roborazziSystemPropertyTaskType().isEnabled())

    @Composable
    private fun ButtonWithoutAName() = Box(Modifier.size(48.dp).clickable {})

    private fun shouldComplain(record: () -> Unit) {
        shouldThrow<AssertionError>(record).message.orEmpty() shouldContain "SpeakableTextPresentCheck"
    }

    @Test
    fun aScreen_isLookedAt() = shouldComplain { recordScreen(picture("screen")) { ButtonWithoutAName() } }

    @Test
    fun aPartOfATest_isLookedAt() {
        compose.setContent { ButtonWithoutAName() }
        shouldComplain { compose.onRoot().recordScreen(picture("part")) }
    }

    @Test
    fun allWindows_areLookedAt() {
        compose.setContent { ButtonWithoutAName() }
        shouldComplain { recordWindows(picture("windows")) }
    }

    /** An empty square: the button has nothing to see either. */
    private fun picture(name: String) = "src/test/screenshots/buttonWithoutAName_$name.png"
}
