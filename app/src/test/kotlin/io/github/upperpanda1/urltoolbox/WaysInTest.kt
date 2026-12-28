package io.github.upperpanda1.urltoolbox

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.upperpanda1.urltoolbox.entry.ACTION_CHECK_COPIED
import io.github.upperpanda1.urltoolbox.entry.ACTION_NEW_CODE
import io.github.upperpanda1.urltoolbox.entry.ACTION_SCAN
import io.github.upperpanda1.urltoolbox.entry.ShortcutActivity
import io.github.upperpanda1.urltoolbox.entry.openIntent
import okhttp3.OkHttp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The ways into the app from outside, as it ships: the share sheet, the icon's shortcuts, the recent apps. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class WaysInTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<UrlToolboxApp>()
    private var scenario: ActivityScenario<MainActivity>? = null

    /** Its start-up hook doesn't run under the test runner; on a phone it does. */
    @Before
    fun setUp() {
        OkHttp.initialize(app)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun copy(text: String) =
        app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))

    /** The app is there already, and its icon's "Check" is tapped. */
    private fun tapCheckAgain() {
        val tap = openIntent(app, ACTION_CHECK_COPIED)
        scenario!!.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, tap) }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text).assertExists() }.isSuccess }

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

    /** The reader of codes can't run here; that it finds the code in a shared picture is shown on the emulators. */
    @Test
    fun aSharedPicture_goesToScan_andSaysWhenItCantBeOpened() {
        val picture = "content://com.example.photos/1".toUri()
        shadowOf(app.contentResolver).registerInputStream(picture, "not a picture".byteInputStream())
        val share =
            Intent(app, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, picture)
        scenario = ActivityScenario.launch(share)

        waitFor("That picture couldn't be opened.")
        compose.onNodeWithTag("screen_Scan").assertIsDisplayed()
    }

    @Test
    fun shortcutCheck_readsWhatWasCopied_onceTheScreenIsThere() {
        copy("https://example.org/copied")

        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).setAction(ACTION_CHECK_COPIED))

        waitFor("Looks okay")
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        compose.onNodeWithText("https://example.org/copied", substring = true).assertExists()
    }

    @Test
    fun shortcutCheck_withNothingCopied_isCheckAsItIs() {
        app.getSystemService(ClipboardManager::class.java).clearPrimaryClip()

        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).setAction(ACTION_CHECK_COPIED))

        waitFor("Paste")
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
    }

    /** Else the answer for the link of before would stand there as if it were about what was copied. */
    @Test
    fun shortcutCheck_withNoTextCopied_leavesNoOlderAnswer() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("Allow camera")
        copy("https://www.example.org/old")
        compose.onNodeWithTag("nav_Check").performClick()
        compose.onNodeWithText("Paste").performClick()
        waitFor("Looks okay")
        val address = ClipData.newRawUri(null, "content://com.example.files/secret.txt".toUri())
        app.getSystemService(ClipboardManager::class.java).setPrimaryClip(address)

        tapCheckAgain()

        compose.waitUntil(
            10_000,
        ) { runCatching { compose.onNodeWithText("Looks okay").assertDoesNotExist() }.isSuccess }
        compose.onNodeWithTag("screen_Check").assertIsDisplayed()
        compose.onNodeWithText("secret.txt", substring = true).assertDoesNotExist()
    }

    /** Coming back to a start by shortcut: Android repeats its intent, which must not read the clipboard again. */
    @Test
    fun comingBackByTheRecentApps_doesntReadWhatWasCopied() {
        copy("https://www.example.org/copied")
        val back = Intent(app, MainActivity::class.java).setAction(ACTION_CHECK_COPIED)

        scenario = ActivityScenario.launch(back.addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))

        waitFor("Allow camera")
        compose.onNodeWithTag("nav_Check").performClick()
        compose.onNodeWithText("copied", substring = true).assertDoesNotExist()
    }

    @Test
    fun theIcon_findsTheAppThatAShortcutOpened() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
        check(info.launchMode == ActivityInfo.LAUNCH_SINGLE_TOP) { "a second copy would open on top" }
    }

    /** Android 16 was seen to refuse the clipboard for a moment, which looks as if nothing had been copied. */
    @Test
    fun shortcutCheck_refusedForAMoment_looksAgain_butNotForLong() {
        app.getSystemService(ClipboardManager::class.java).clearPrimaryClip()
        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).setAction(ACTION_CHECK_COPIED))
        waitFor("Paste")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        copy("https://www.example.org/copied")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        waitFor("Looks okay")

        app.getSystemService(ClipboardManager::class.java).clearPrimaryClip()
        tapCheckAgain()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        copy("a password")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

        compose.onNodeWithText("a password", substring = true).assertDoesNotExist()
    }

    /** Android may take the app away before its first screen was drawn; where it was going has to outlive that. */
    @Test
    fun whereAShortcutLeads_outlivesAStartThatWasCutShort() {
        startCutShortAndAgain(ACTION_NEW_CODE).use { waitFor("Kind: Link or text") }
    }

    @Test
    fun theWishToCheckWhatWasCopied_outlivesAStartThatWasCutShort() {
        copy("https://www.example.org/copied")

        startCutShortAndAgain(ACTION_CHECK_COPIED).use { waitFor("Looks okay") }
    }

    private fun startCutShortAndAgain(action: String): ActivityController<MainActivity> {
        val saved = Bundle()
        val intent = Intent(app, MainActivity::class.java).setAction(action)
        Robolectric
            .buildActivity(MainActivity::class.java, intent)
            .create()
            .saveInstanceState(saved)
            .destroy()
        return Robolectric.buildActivity(MainActivity::class.java, intent).setup(saved).windowFocusChanged(true)
    }

    /** Android closes everything a shortcut's activity belongs to, so the shortcuts go through one without a face. */
    @Test
    fun shortcuts_openTheAppThatIsThere_withWhatWasTypedInIt() {
        for (action in listOf(ACTION_SCAN, ACTION_CHECK_COPIED, ACTION_NEW_CODE)) {
            ActivityScenario.launch<ShortcutActivity>(Intent(app, ShortcutActivity::class.java).setAction(action))
            val next = checkNotNull(shadowOf(app).nextStartedActivity) { "$action opened nothing" }

            check(next.component == ComponentName(app, MainActivity::class.java) && next.action == action) { "$next" }
            val kept =
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            check(next.flags == kept) { "flags of $next" }
        }
        val info = app.packageManager.getActivityInfo(ComponentName(app, ShortcutActivity::class.java), 0)
        check(!info.exported && info.taskAffinity.isNullOrEmpty()) { "$info" }
    }
}
