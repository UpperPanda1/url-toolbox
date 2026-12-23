package io.github.upperpanda1.urltoolbox

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import okhttp3.OkHttp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The whole app as it ships: its own dependency graph, database and settings file, with nothing replaced. Checks the
 * joins between the screens, which tests with stand-ins can't.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<UrlToolboxApp>()
    private var scenario: ActivityScenario<MainActivity>? = null

    /** Its start-up hook doesn't run under the test runner; on a phone it does. */
    @Before
    fun setUp() = OkHttp.initialize(app)

    @After
    fun close() {
        scenario?.close()
    }

    private fun launch(hasCamera: Boolean = true) {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, hasCamera)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitFor(text: String) =
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text).assertExists() }.isSuccess }

    @Test
    fun firstStart_explainsTheCamera_andNeverAsksByItself() {
        launch()

        waitFor("Allow camera")
        compose.onNodeWithText("Scan a picture").assertIsDisplayed()
        scenario!!.onActivity { activity ->
            check(shadowOf(activity).lastRequestedPermission == null) { "asked before anyone tapped" }
        }

        compose.onNodeWithText("Allow camera").performClick()
        scenario!!.onActivity { activity ->
            check(shadowOf(activity).lastRequestedPermission.requestedPermissions.single() == CAMERA)
        }
    }

    @Test
    fun aDeviceWithoutACamera_canStillScanPictures() {
        launch(hasCamera = false)

        waitFor("This device has no camera")
        compose.onNodeWithText("Scan a picture").performClick()

        check(shadowOf(app).nextStartedActivity != null) { "no picker opened" }
    }

    @Test
    fun emptyLibrary_settings_licences_andBack() {
        launch()
        waitFor("Allow camera")

        compose.onNodeWithTag("nav_Library").performClick()
        waitFor("Nothing saved yet")
        compose.onNodeWithContentDescription("Settings").performClick()
        waitFor("There are no scans to clear.")
        compose.onNodeWithText("Licences").performScrollTo().performClick()
        compose.onNodeWithTag("screen_Licences").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Scan a code").performClick()
        waitFor("Allow camera")
    }

    @Test
    fun aSharedLink_opensInCheck() {
        val share =
            Intent(app, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Look: http://192.168.1.1/")
        scenario = ActivityScenario.launch(share)

        waitFor("Careful")
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
    }

    @Test
    fun aPastedLink_isStillThereAfterALookAtTheScanner() {
        launch()
        waitFor("Allow camera")
        val clipboard = app.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(null, "https://example.org/pasted"))

        compose.onNodeWithTag("nav_Check").performClick()
        compose.onNodeWithText("Paste").performClick()
        waitFor("Looks okay")
        compose.onNodeWithTag("nav_Scan").performClick()
        waitFor("Allow camera")
        compose.onNodeWithTag("nav_Check").performClick()

        compose.onNodeWithText("Looks okay").assertIsDisplayed()
    }

    private companion object {
        const val CAMERA = android.Manifest.permission.CAMERA
    }
}
