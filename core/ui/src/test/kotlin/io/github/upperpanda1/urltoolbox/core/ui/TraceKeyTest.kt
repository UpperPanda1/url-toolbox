package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Without it, text has made-up widths.
@Config(sdk = [37], qualifiers = "w360dp-h640dp-xhdpi")
class TraceKeyTest {
    @get:Rule
    val compose = createComposeRule()

    /** Deceptive hosts are long, so that is where a label with the host in it made a key of two lines. */
    @Test
    fun key_withALongHost_isAsHighAsEveryOther() {
        compose.setContent { MaterialTheme { TraceKey(LONG_HOST) {} } }

        compose
            .onNode(hasClickAction())
            .getUnclippedBoundsInRoot()
            .height shouldBe 40.dp
    }

    @Test
    fun host_isNamedWholeBeforeTheTap_andToTalkBack() {
        compose.setContent { MaterialTheme { TraceKey(LONG_HOST) {} } }

        compose.onNodeWithText("Tracing contacts $LONG_HOST.").assertExists()
        compose.onNodeWithContentDescription("Trace redirects, contacts $LONG_HOST").assertHasClickAction()
    }

    private companion object {
        const val LONG_HOST = "amazon.com.account-verify.example.net"
    }
}
