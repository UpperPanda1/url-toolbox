package io.github.upperpanda1.urltoolbox

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.testing.MadeUpAndroidKeyStore
import io.github.upperpanda1.urltoolbox.entry.ACTION_CHECK_COPIED
import io.github.upperpanda1.urltoolbox.entry.ACTION_NEW_CODE
import io.github.upperpanda1.urltoolbox.entry.ACTION_SCAN
import io.github.upperpanda1.urltoolbox.entry.ShortcutActivity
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
import java.io.File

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

    private fun installABrowser() {
        val browser = ComponentName("com.example.browser", "com.example.browser.Main")
        shadowOf(app.packageManager).run {
            addActivityIfNotPresent(browser)
            addIntentFilterForActivity(
                browser,
                IntentFilter(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addDataScheme("https")
                },
            )
        }
    }

    private fun launch(hasCamera: Boolean = true) {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, hasCamera)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun copy(text: String) =
        app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))

    private fun waitFor(
        text: String,
        substring: Boolean = false,
    ) = compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text, substring).assertExists() }.isSuccess }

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

    /** Without it Android doesn't tell the screens where the keyboard is, and it covers the lower fields of a form. */
    @Test
    fun theKeyboard_isAnnouncedToTheScreens() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
        check(info.softInputMode == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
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

    /** The one way to reach the people who make this. It opens the browser and sends nothing. */
    @Test
    fun settings_leadToWhereQuestionsCanBeAsked() {
        installABrowser()
        launch()
        waitFor("Allow camera")
        compose.onNodeWithContentDescription("Settings").performClick()

        compose.onNodeWithText("Source code and questions").performScrollTo().performClick()

        val opened = checkNotNull(shadowOf(app).nextStartedActivity) { "nothing opened" }
        check(opened.dataString == "https://github.com/UpperPanda1/url-toolbox") { "opened $opened" }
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

    /** Android closes everything a shortcut's own activity belongs to, so the shortcuts go through one without a face. */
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

    /**
     * The shortener from end to end, against a made-up internet: a proxy on this machine that answers for spoo.me and
     * notes every host the app wants to reach. Nothing is contacted before the tap on the button that names it.
     */
    @Test
    fun pasteShortenKeepDeleteUndo() {
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            internet.answers(
                """{"alias":"x7Kq2a","short_url":"https://spoo.me/x7Kq2a","status":"ACTIVE"}""",
                code = 201,
            )
            compose.onNodeWithTag("nav_Make").performClick()
            compose.onNodeWithText("Short link").performClick()
            pasteIn("Make", "https://www.example.org/lemon?utm_source=x")
            waitFor("Shorten \u00B7 sends to spoo.me")
            compose.onNodeWithTag("shorten_send").performScrollTo().performClick()
            waitFor("Short links are public")
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted} before the reader agreed" }
            internet.checkInPlace()
            compose.onNodeWithText("Shorten").performClick()

            waitFor("Shortened")
            check(internet.contacted == listOf("spoo.me:443")) { "contacted ${internet.contacted}" }
            check(internet.lastBody() == """{"long_url":"https://www.example.org/lemon"}""") { internet.lastBody() }
            waitFor("Saved to Library")

            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("spoo.me/x7Kq2a")
            compose.onNodeWithText("spoo.me/x7Kq2a").performClick()
            waitFor("Goes to")
            compose.onNodeWithText("Delete").performScrollTo().performClick()
            waitFor("Nothing saved yet")
            compose.onNodeWithText("Undo").performClick()
            waitFor("spoo.me/x7Kq2a")

            // The same link again: given back from the Library, without asking spoo.me.
            compose.onNodeWithTag("nav_Make").performClick()
            compose.onNodeWithText("Shorten another").performClick()
            compose.onNodeWithText("Paste").performClick()
            waitFor("Shorten \u00B7 sends to spoo.me")
            compose.onNodeWithTag("shorten_send").performScrollTo().performClick()
            waitFor("You made this one before.")
            check(internet.contacted.size == 1) { "contacted ${internet.contacted}" }
        }
    }

    /**
     * T.LY from "needs your own key" to a link in the Library and back to no key: the way there from Make and back, the
     * app's own key file, sealed by its own code, and the request the key goes out with.
     */
    @Test
    fun addAKey_shortenWithIt_removeIt() {
        MadeUpAndroidKeyStore.install()
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            internet.answers("""{"short_url":"https://t.ly/x7K","long_url":"https://www.example.org/lemon"}""")
            compose.onNodeWithTag("nav_Make").performClick()
            compose.onNodeWithText("Short link").performClick()
            pasteIn("Make", "https://www.example.org/lemon")
            waitFor("Shorten \u00B7 sends to spoo.me")
            compose.onNodeWithContentDescription("Show Service").performScrollTo().performClick()
            compose.onNodeWithText("t.ly").performScrollTo().performClick()
            waitFor("t.ly needs your own key")
            compose.onNodeWithText("Add key").performScrollTo().performClick()

            compose.onNodeWithTag("screen_Keys").assertIsDisplayed()
            waitFor("Needed for t.ly, which charges for its keys.")
            compose.onNodeWithContentDescription("Add key for t.ly").performClick()
            compose.onNodeWithTag("key_field").performTextInput("made-up-key-1")
            tap("Save")
            waitFor("Key saved.")
            val file = app.filesDir.resolve("datastore/api_keys.preferences_pb").readText(Charsets.ISO_8859_1)
            check("made-up" !in file) { "the key can be read in the file" }
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted} to add a key" }

            // Back is Make again, with its link.
            compose.onNodeWithContentDescription("Back").performClick()
            waitFor("Shorten \u00B7 sends to t.ly")
            internet.checkInPlace()
            compose.onNodeWithTag("shorten_send").performScrollTo().performClick()
            waitFor("You can manage it later on t.ly.", substring = true)
            compose.onNodeWithText("Shorten").performClick()
            waitFor("Short links are public. You can manage this one on t.ly.")
            check(internet.contacted == listOf("api.t.ly:443")) { "contacted ${internet.contacted}" }
            check(internet.lastKey() == "Bearer made-up-key-1") { "sent another key" }
            check(internet.lastBody() == """{"long_url":"https://www.example.org/lemon","domain":"https://t.ly/"}""")

            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("t.ly/x7K")

            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Keys").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Remove key for t.ly").performClick()
            waitFor("Remove the key for t.ly?")
            compose.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
            waitFor("Needed for t.ly, which charges for its keys.")
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithTag("screen_Settings").assertIsDisplayed()
        }
    }

    /**
     * VirusTotal from "needs your own free key" to a verdict: the way to the keys and back, one question to the server
     * the button names, and a report that goes when the link changes.
     */
    @Test
    fun addAKey_askVirusTotal_changeTheLink() {
        MadeUpAndroidKeyStore.install()
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            internet.answers(
                """{"data":{"type":"url","id":"abc","attributes":{"last_analysis_date":1798106400,
                "last_analysis_stats":{"malicious":5,"suspicious":2,"harmless":60,"undetected":13,"timeout":4}}}}""",
            )
            pasteIn("Check", "https://www.example.org/parcel?utm_source=x")
            waitFor("Looks okay")
            compose.onNodeWithContentDescription("Show VirusTotal").performScrollTo().performClick()
            compose.onNodeWithText("Add key").performScrollTo().performClick()
            waitFor("Free, for private use only. With one, Check can ask VirusTotal about a link.")
            compose.onNodeWithContentDescription("Add key for virustotal.com").performScrollTo().performClick()
            compose.onNodeWithTag("key_field").performTextInput("made-up-key-1")
            tap("Save")
            waitFor("Key saved.")
            compose.onNodeWithContentDescription("Back").performClick()

            waitFor("Look up on virustotal.com")
            compose.onNodeWithText("Looks okay").assertExists()
            val files = app.dataDir.walk().filter { it.isFile && "made-up-key" in it.readText(Charsets.ISO_8859_1) }
            check(files.none()) { "the key can be read in ${files.toList()}" }
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted} before the tap" }
            internet.checkInPlace()
            compose.onNodeWithText("Look up on virustotal.com").performScrollTo().performClick()

            waitFor("7 of 80 scanners flag it.")
            compose.onNodeWithText("Danger").assertExists()
            compose.onNodeWithText("Scanners flag this link").assertExists()
            check(internet.contacted == listOf("www.virustotal.com:443")) { "contacted ${internet.contacted}" }
            check(internet.lastKey() == "made-up-key-1") { "sent another key" }

            compose.onNodeWithText("Put back").performScrollTo().performClick()
            waitFor("Looks okay")
            waitFor("Look up on virustotal.com")
            check(internet.contacted.size == 1) { "contacted ${internet.contacted}" }
        }
    }

    /** SmartLnks: their website opens in the browser, and the app itself contacts nobody. */
    @Test
    fun shortenOnAWebsite_andBringTheLinkBack_offline() {
        installABrowser()
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            compose.onNodeWithTag("nav_Make").performClick()
            compose.onNodeWithText("Short link").performClick()
            pasteIn("Make", "https://www.example.org/lemon")
            waitFor("Shorten \u00B7 sends to spoo.me")
            compose.onNodeWithContentDescription("Show Service").performScrollTo().performClick()
            compose.onNodeWithText("smartlnks.com").performScrollTo().performClick()
            waitFor("Copy and open smartlnks.com")
            compose.onNodeWithText("Copy and open smartlnks.com").performScrollTo().performClick()
            waitFor("Your link is copied")
            val browser = checkNotNull(shadowOf(app).nextStartedActivity) { "no browser opened" }
            check(browser.dataString == "https://smartlnks.com/") { "opened $browser" }

            // The phone was turned meanwhile; that Android may end the app, too, is in KeysAndWebsitesTest.
            scenario!!.recreate()
            waitFor("Your link is copied")
            app
                .getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(null, "https://smartlnks.com/x7K"))
            compose.onNodeWithText("Paste").performScrollTo().performClick()
            waitFor("Save to Library")
            compose.onNodeWithText("Save to Library").performScrollTo().performClick()
            waitFor("Saved to Library")
            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("smartlnks.com/x7K")
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted}" }
        }
    }

    /** From Check to Make with the link as it stands there, and Back to Check. */
    @Test
    fun aCheckedLink_goesToMake_andBack() {
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            pasteIn("Check", "https://www.example.org/lemon?utm_source=x")
            waitFor("Looks okay")

            compose.onNodeWithText("Shorten").performScrollTo().performClick()

            compose.onNodeWithTag("screen_Make").assertIsDisplayed()
            waitFor("Shorten \u00B7 sends to spoo.me")
            compose.onNodeWithText("https://www.example.org/lemon").assertIsDisplayed()
            scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor("Looks okay")
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted}" }
        }
    }

    /** A QR code from end to end: made, kept, opened, deleted and brought back, without a word to anyone. */
    @Test
    fun makeACode_keepDeleteUndo_offline() {
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            pasteIn("Make", "https://www.example.org/lemon?utm_source=x")
            waitFor("Cleaned (1 removed)")
            compose.onNodeWithContentDescription("QR code: https://www.example.org/lemon").assertExists()
            compose.onNodeWithContentDescription("Show Look").performScrollTo().performClick()
            compose.onNodeWithText("Candy").performScrollTo().performClick()
            compose.onNodeWithText("Save to Library").performScrollTo().performClick()
            waitFor("Saved to Library")

            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("www.example.org")
            compose.onNodeWithText("QR code \u00B7 Link", substring = true).performClick()
            waitFor("Save picture")
            compose.onNodeWithText("Delete").performScrollTo().performClick()
            waitFor("Nothing saved yet")
            compose.onNodeWithText("Undo").performClick()
            waitFor("www.example.org")
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted}" }
        }
    }

    /** A form from end to end: typed, kept over a look at another tab, saved, and listed without its password. */
    @Test
    fun aWifiForm_becomesACodeInTheLibrary_offline() {
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            compose.onNodeWithTag("nav_Make").performClick()
            compose.onNodeWithText("Kind: Link or text").assertIsDisplayed()
            compose.onNodeWithContentDescription("Show Kind: Link or text").performClick()
            compose.onNodeWithText("Wi-Fi").performClick()
            compose.onNodeWithTag("field_NETWORK").performTextInput("Cafe Pixel")
            compose.onNodeWithTag("field_PASSWORD").performTextInput("lemon-tart")
            compose.onNodeWithTag("field_PASSWORD").performImeAction()
            waitForCode("Wi-Fi \u00B7 Cafe Pixel")

            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("Nothing saved yet")
            compose.onNodeWithTag("nav_Make").performClick()
            waitForCode("Wi-Fi \u00B7 Cafe Pixel")
            compose.onNodeWithText("Save to Library").performScrollTo().performClick()
            waitFor("Saved to Library")

            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("Cafe Pixel")
            compose.onNodeWithText("QR code \u00B7 Wi-Fi", substring = true).performClick()
            waitFor("Save picture")
            compose.onNodeWithText("lemon", substring = true).assertDoesNotExist()
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted}" }
        }
    }

    /**
     * Label, folder and tag from the card to the database and back: found by each of them, deleted, and whole again
     * after Undo. It starts with a code made here, because the reader of scanned ones can't run in this test.
     */
    @Test
    fun organise_findDeleteUndo_offline() {
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            pasteIn("Make", "WIFI:S:Pixel-5G;T:WPA;P:lemon-tart;;")
            compose.waitUntil(10_000) {
                runCatching { compose.onNodeWithText("Save to Library").assertExists() }.isSuccess
            }
            compose.onNodeWithText("Save to Library").performScrollTo().performClick()
            waitFor("Saved to Library")
            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("QR code", substring = true)
            compose.onNodeWithText("QR code", substring = true).performClick()
            organiseAsOffice()

            // The name leads, what the code is stays below it, and it is in its folder and under its tag.
            waitFor("Office")
            tap("Folders")
            tap("Work")
            waitFor("Office")
            compose.onNodeWithContentDescription("Back").performClick()
            tap("Tags")
            tap("guests")
            waitFor("Office")
            tap("Rename")
            compose.onNode(hasSetTextAction()).performTextReplacement("visitors")
            tap("Save")
            waitFor("visitors")
            compose.onNodeWithContentDescription("Back").performClick()
            tap("All")

            search("visit")
            waitFor("Tag: visitors", substring = true)
            search("lemon")
            waitFor("Nothing found")
            search("office")
            waitFor("Office")

            compose.onNodeWithText("Office").performTouchInput { longClick() }
            waitFor("1 selected")
            compose.onNodeWithText("Delete").performClick()
            waitFor("Nothing saved yet")
            tap("Undo")
            waitFor("Office")
            search("work")
            waitFor("Folder: Work", substring = true)
            search("visitors")
            waitFor("Tag: visitors", substring = true)
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted}" }
        }
    }

    /**
     * To another phone and back, as far as one phone can show it: exported, deleted, imported, and found again by its
     * tag. Only Android's own window is played here. The key of a service stays where it is.
     */
    @Test
    fun export_delete_import_offline() {
        MadeUpAndroidKeyStore.install()
        launch()
        waitFor("Allow camera")
        MadeUpInternet().use { internet ->
            pasteIn("Make", "WIFI:S:Pixel-5G;T:WPA;P:lemon-tart;;")
            waitForCode("Wi-Fi \u00B7 Pixel-5G")
            compose.onNodeWithText("Save to Library").performScrollTo().performClick()
            waitFor("Saved to Library")
            compose.onNodeWithTag("nav_Library").performClick()
            waitFor("QR code", substring = true)
            compose.onNodeWithText("QR code", substring = true).performClick()
            organiseAsOffice()
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Keys").performScrollTo().performClick()
            waitFor("Needed for t.ly, which charges for its keys.")
            compose.onNodeWithContentDescription("Add key for t.ly").performClick()
            compose.onNodeWithTag("key_field").performTextInput("made-up-key-1")
            tap("Save")
            waitFor("Key saved.")
            compose.onNodeWithContentDescription("Back").performClick()

            waitFor("Export")
            compose.onNodeWithText("Export").performScrollTo().performClick()
            waitFor("1 item goes into the file in plain text, with 1 Wi-Fi password.", substring = true)
            tap("Choose a place")
            val file = File.createTempFile("export", ".json")
            choose(file, Intent.ACTION_CREATE_DOCUMENT)
            waitFor("Exported 1 item.")
            check("Office" in file.readText() && "made-up" !in file.readText()) { file.readText() }

            compose.onNodeWithContentDescription("Back").performClick()
            waitFor("Office")
            compose.onNodeWithText("Office").performTouchInput { longClick() }
            compose.onNodeWithText("Delete").performClick()
            waitFor("Nothing saved yet")

            compose.onNodeWithContentDescription("Settings").performClick()
            waitFor("Nothing to export yet. A file from another phone can be imported.")
            compose.onNodeWithText("Import").performScrollTo().performClick()
            choose(file, Intent.ACTION_OPEN_DOCUMENT)
            waitFor("1 is new.")
            compose.onNode(hasText("Import") and hasAnyAncestor(isDialog())).performClick()
            waitFor("1 item imported.")
            compose.onNodeWithContentDescription("Back").performClick()
            tap("All")
            search("guests")
            waitFor("Office")
            check(internet.contacted.isEmpty()) { "contacted ${internet.contacted}" }
        }
    }

    /** What the reader does in Android's window for files. */
    private fun choose(
        file: File,
        action: String,
    ) {
        compose.waitForIdle()
        scenario!!.onActivity { activity ->
            val asked = checkNotNull(shadowOf(activity).nextStartedActivityForResult) { "no window opened" }.intent
            check(asked.action == action) { "opened $asked" }
            shadowOf(activity).receiveResult(asked, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        }
    }

    private fun organiseAsOffice() {
        waitFor("Organise")
        compose.onNodeWithContentDescription("Show Organise").performScrollTo().performClick()
        inCard("Label").performScrollTo().performClick()
        compose.onNodeWithText("Name").performTextInput("Office")
        tap("Blue")
        tap("Done")
        waitForInSheet("Office")
        inCard("Folder").performScrollTo().performClick()
        tap("New folder")
        compose.onNodeWithText("Name").performTextInput("Work")
        tap("Save")
        waitForInSheet("Work")
        inCard("Tags").performScrollTo().performClick()
        compose.onNodeWithText("Add a tag").performTextInput("guests")
        tap("Done")
        waitForInSheet("guests")
        // The sheet is a window of its own, which the activity's Back doesn't reach.
        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithTag("code_sheet").assertDoesNotExist() }.isSuccess
        }
    }

    /** The list under the sheet has words like these, too. */
    private fun inCard(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("organise_card")))

    private fun waitForInSheet(text: String) =
        compose.waitUntil(10_000) {
            runCatching { inCard(text).assertExists() }.isSuccess
        }

    private fun search(text: String) = compose.onNodeWithTag("library_search").performTextReplacement(text)

    private fun tap(text: String) {
        waitFor(text)
        compose.onNodeWithText(text).performClick()
    }

    /** A text waits in one half while the other one is on show, and in another tab. */
    @Test
    fun bothHalvesOfMake_keepWhatWasTyped() {
        launch()
        waitFor("Allow camera")
        pasteIn("Make", "Table 12")
        waitForCode("Table 12")
        compose.onNodeWithText("Short link").performClick()
        compose.onNodeWithText("Paste").performClick()
        waitFor("No link found in that text.")

        compose.onNodeWithText("QR code").performClick()
        waitForCode("Table 12")
        compose.onNodeWithTag("nav_Library").performClick()
        compose.onNodeWithTag("nav_Make").performClick()
        waitForCode("Table 12")
        compose.onNodeWithText("Short link").performClick()
        waitFor("No link found in that text.")
    }

    /** From Check to a QR code with the link as it stands there, and Back to Check. */
    @Test
    fun aCheckedLink_becomesACode_andBack() {
        launch()
        waitFor("Allow camera")
        pasteIn("Check", "https://www.example.org/lemon?utm_source=x")
        waitFor("Looks okay")
        compose.onNodeWithContentDescription("Put back utm_source").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithText("Put back").assertDoesNotExist() }.isSuccess
        }

        compose.onNodeWithText("Make QR code").performScrollTo().performClick()

        waitForCode("https://www.example.org/lemon?utm_source=x")
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Looks okay")
    }

    private fun waitForCode(caption: String) =
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithContentDescription("QR code: $caption").assertExists() }.isSuccess
        }

    private fun pasteIn(
        tab: String,
        text: String,
    ) {
        app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
        compose.onNodeWithTag("nav_$tab").performClick()
        compose.onNodeWithText("Paste").performClick()
    }

    private companion object {
        const val CAMERA = android.Manifest.permission.CAMERA
    }
}
