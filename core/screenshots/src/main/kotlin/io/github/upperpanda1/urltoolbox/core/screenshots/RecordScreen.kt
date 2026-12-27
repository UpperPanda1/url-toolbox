package io.github.upperpanda1.urltoolbox.core.screenshots

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeActivityScenarioOption
import com.github.takahirom.roborazzi.RoborazziComposeCaptureOption
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage

/**
 * Records [content] as a picture, or compares it with the recorded one, and looks at it for accessibility: what
 * [AccessibilityLook] finds fails the test. Only while Roborazzi records or verifies, as in the gate.
 *
 * @param oneScreen see [AccessibilityLook.atAllWindows].
 */
@OptIn(ExperimentalRoborazziApi::class)
fun recordScreen(
    path: String,
    options: RoborazziComposeOptions = RoborazziComposeOptions(),
    oneScreen: Boolean = true,
    content: @Composable () -> Unit,
) = captureRoboImage(
    path,
    roborazziComposeOptions = options.builder().addOption(LookAfterwards(path, oneScreen)).build(),
    content = content,
)

/** The same for what a test has set up itself. */
fun SemanticsNodeInteraction.recordScreen(path: String) {
    captureRoboImage(path)
    lookNow(path)
}

/** The same for all windows, where a dialog or a sheet is on show. */
@OptIn(ExperimentalRoborazziApi::class)
fun recordWindows(
    path: String,
    oneScreen: Boolean = true,
) {
    captureScreenRoboImage(path)
    lookNow(path, oneScreen)
}

private fun lookNow(
    path: String,
    oneScreen: Boolean = true,
) = InstrumentationRegistry.getInstrumentation().runOnMainSync { look(path, oneScreen) }

/** After the picture was taken, so that looking can't change it. */
@OptIn(ExperimentalRoborazziApi::class)
private class LookAfterwards(
    private val path: String,
    private val oneScreen: Boolean,
) : RoborazziComposeActivityScenarioOption,
    RoborazziComposeCaptureOption {
    private lateinit var scenario: ActivityScenario<out Activity>

    override fun configureWithActivityScenario(scenario: ActivityScenario<out Activity>) {
        this.scenario = scenario
    }

    override fun beforeCapture() = Unit

    override fun afterCapture() {
        scenario.onActivity { look(path, oneScreen) }
    }
}

private fun look(
    path: String,
    oneScreen: Boolean,
) {
    val findings = AccessibilityLook.atAllWindows(oneScreen)
    if (findings.isNotEmpty()) throw AssertionError("$path:\n" + findings.joinToString("\n"))
}
