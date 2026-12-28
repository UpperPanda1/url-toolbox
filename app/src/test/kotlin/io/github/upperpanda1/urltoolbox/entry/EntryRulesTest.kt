package io.github.upperpanda1.urltoolbox.entry

import android.content.Intent
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import okhttp3.OkHttp
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val APP = "io.github.upperpanda1.urltoolbox"

class EntryRouterTest {
    private fun route(
        kind: IncomingKind,
        text: String? = null,
        readOnly: Boolean = false,
        again: Boolean = false,
    ) = EntryRouter.route(IncomingIntent(kind, text, readOnly, again))

    @Test
    fun route_sharedText_isChecked() {
        route(IncomingKind.SHARE, "look https://example.com/") shouldBe EntryRequest.Check("look https://example.com/")
    }

    @Test
    fun route_viewedWebLink_isChecked() {
        route(IncomingKind.VIEW, "https://example.com/a") shouldBe EntryRequest.Check("https://example.com/a")
        route(IncomingKind.VIEW, "HTTP://example.com/") shouldBe EntryRequest.Check("HTTP://example.com/")
    }

    @Test
    fun route_viewedNonWebLink_isIgnored() {
        // The manifest only takes http and https; anything else reaching us is not ours to open.
        route(IncomingKind.VIEW, "javascript:alert(1)") shouldBe EntryRequest.None
    }

    @Test
    fun route_checkLinkSelection_isChecked() {
        route(IncomingKind.CHECK_SELECTION, "example.com") shouldBe EntryRequest.Check("example.com")
    }

    @Test
    fun route_cleanLinkSelection_isCleaned_unlessReadOnly() {
        route(IncomingKind.CLEAN_SELECTION, "https://a.example/?utm_source=x") shouldBe
            EntryRequest.Clean("https://a.example/?utm_source=x")
        // Nothing can be handed back to a read-only field, so it opens Check instead.
        route(IncomingKind.CLEAN_SELECTION, "https://a.example/", readOnly = true) shouldBe
            EntryRequest.Check("https://a.example/")
    }

    @Test
    fun route_emptyOrOther_isIgnored() {
        route(IncomingKind.SHARE, "   ") shouldBe EntryRequest.None
        route(IncomingKind.SHARE, null) shouldBe EntryRequest.None
        route(IncomingKind.OTHER, "https://example.com/") shouldBe EntryRequest.None
    }

    @Test
    fun route_sharedPicture_isRead() {
        route(IncomingKind.PICTURE, "content://com.example.photos/7") shouldBe
            EntryRequest.ReadPicture("content://com.example.photos/7")
    }

    /** A `file:` address would be read with our own rights, not with those of the app that shares. */
    @Test
    fun route_pictureThatIsNoContent_isIgnored() {
        for (address in listOf("file:///data/data/$APP/databases/library.db", "https://example.org/a.png", "", null)) {
            route(IncomingKind.PICTURE, address) shouldBe EntryRequest.None
        }
    }

    @Test
    fun route_shortcutsAndTile_openTheirScreen_whateverComesWithThem() {
        route(IncomingKind.SCAN) shouldBe EntryRequest.Scan
        route(IncomingKind.CHECK_COPIED, "https://example.org") shouldBe EntryRequest.CheckCopied
        route(IncomingKind.NEW_CODE) shouldBe EntryRequest.NewCode
    }

    /** From the list of recent apps Android repeats the intent. A copied password must not be read because of that. */
    @Test
    fun route_comingBack_readsNeitherTheClipboardNorThePictureAgain() {
        route(IncomingKind.CHECK_COPIED, again = true) shouldBe EntryRequest.None
        route(IncomingKind.PICTURE, "content://com.example.photos/7", again = true) shouldBe EntryRequest.None
        route(IncomingKind.SHARE, "https://example.org", again = true) shouldBe
            EntryRequest.Check("https://example.org")
    }

    @Test
    fun route_hugeText_isCutJustPastTheLimit() {
        val huge = "x".repeat(MAX_INPUT_CHARS + 50)

        (route(IncomingKind.SHARE, huge) as EntryRequest.Check).text.length shouldBe MAX_INPUT_CHARS + 1
    }
}

/** What Android really hands over, read from an [Intent]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 37])
class IntentReaderTest {
    private val picture = "content://com.example.photos/7".toUri()

    @Test
    fun sharedPicture_isItsAddress_evenWithWordsBeside() {
        val share =
            Intent(Intent.ACTION_SEND)
                .setType("image/jpeg")
                .putExtra(Intent.EXTRA_STREAM, picture)
                .putExtra(Intent.EXTRA_TEXT, "Look")

        share.toIncoming() shouldBe IncomingIntent(IncomingKind.PICTURE, picture.toString())
    }

    @Test
    fun sharedPicture_withoutAnAddress_hasNone() {
        Intent(Intent.ACTION_SEND).setType("image/png").toIncoming() shouldBe IncomingIntent(IncomingKind.PICTURE, null)
        Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, "text").toIncoming() shouldBe
            IncomingIntent(IncomingKind.PICTURE, null)
    }

    @Test
    fun comingBackByTheRecentApps_isKnown() {
        val back = Intent(ACTION_CHECK_COPIED).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        back.toIncoming() shouldBe IncomingIntent(IncomingKind.CHECK_COPIED, null, again = true)
    }

    @Test
    fun ourOwnActions_areKnown() {
        Intent(ACTION_SCAN).toIncoming().kind shouldBe IncomingKind.SCAN
        Intent(ACTION_CHECK_COPIED).toIncoming().kind shouldBe IncomingKind.CHECK_COPIED
        Intent(ACTION_NEW_CODE).toIncoming().kind shouldBe IncomingKind.NEW_CODE
        Intent(Intent.ACTION_MAIN).toIncoming().kind shouldBe IncomingKind.OTHER
    }
}

class BrowserPickerTest {
    private val own = "io.github.upperpanda1.urltoolbox"

    private fun pick(
        browsers: List<String>,
        default: String? = null,
        customTabs: Set<String> = emptySet(),
    ) = BrowserPicker.pick(BrowserCandidates(browsers, default, customTabs, own))

    @Test
    fun pick_defaultBrowser_isUsed_withACustomTabWhenItHasOne() {
        pick(
            listOf("org.mozilla.firefox", "com.brave.browser"),
            default = "com.brave.browser",
            customTabs = setOf("com.brave.browser"),
        ) shouldBe
            BrowserChoice.Launch("com.brave.browser", customTab = true)
    }

    @Test
    fun pick_oneBrowser_isUsedWithoutAChooser() {
        pick(listOf("org.mozilla.firefox")) shouldBe BrowserChoice.Launch("org.mozilla.firefox", customTab = false)
    }

    @Test
    fun pick_severalAndNoDefault_offersAChooserOfRealBrowsers() {
        pick(listOf("org.mozilla.firefox", own, "com.brave.browser")) shouldBe
            BrowserChoice.Chooser(listOf("org.mozilla.firefox", "com.brave.browser"))
    }

    @Test
    fun pick_neverChoosesUrlToolbox_evenAsTheDefault() {
        // A reader who made URL Toolbox their default browser still gets a real browser on Open.
        pick(listOf(own, "org.mozilla.firefox"), default = own) shouldBe
            BrowserChoice.Launch("org.mozilla.firefox", customTab = false)
        pick(listOf(own), default = own) shouldBe BrowserChoice.None
    }

    @Test
    fun pick_noBrowser_isNone() {
        pick(emptyList()) shouldBe BrowserChoice.None
    }
}

class LongTextTest {
    /** Cutting the text here would cut it in the other app too, when Clean link puts it back. */
    @Test
    fun route_longSelectionToClean_isKeptWhole() {
        val text = "https://a.example/?utm_source=x " + "words ".repeat(2_000)
        EntryRouter.route(IncomingIntent(IncomingKind.CLEAN_SELECTION, text)) shouldBe EntryRequest.Clean(text)
    }
}

class CleanSelectionTest {
    /** Each pair is a link as written in the selection and the cleaned link the engine gives for it. */
    private fun clean(
        selection: String,
        vararg links: Pair<String, String>,
    ) = cleanSelection(selection, links.map { (written, cleaned) -> CleanedLink(written, cleaned) })

    @Test
    fun cleanSelection_replacesTheLinkInsideTheSelection() {
        clean(
            "see https://a.example/p?utm_source=x ok",
            "https://a.example/p?utm_source=x" to "https://a.example/p",
        ) shouldBe "see https://a.example/p ok"
    }

    @Test
    fun cleanSelection_linkWrittenDifferentlyFromTheEnginesForm_isReplaced() {
        clean("https://A.example?utm_source=x", "https://A.example?utm_source=x" to "https://a.example/") shouldBe
            "https://a.example/"
    }

    @Test
    fun cleanSelection_linkWithoutAScheme_staysWithoutOne() {
        clean("a.example/p?utm_source=x", "a.example/p?utm_source=x" to "https://a.example/p") shouldBe "a.example/p"
    }

    @Test
    fun cleanSelection_severalLinks_allReplaced_longestFirst() {
        clean(
            "https://a.example/?gclid=1 and https://a.example/?gclid=12",
            "https://a.example/?gclid=1" to "https://a.example/",
            "https://a.example/?gclid=12" to "https://a.example/",
        ) shouldBe "https://a.example/ and https://a.example/"
    }

    @Test
    fun cleanSelection_nothingToClean_isNull() {
        clean("https://a.example/").shouldBeNull()
    }
}

/** The engine and the rule together, as the Clean link action runs them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CleanSelectionWithEngineTest {
    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    private fun clean(selection: String) =
        cleanSelection(
            selection,
            engine.inspectAll(selection).mapNotNull {
                it.cleanedLink()
            },
        )

    @Test
    fun cleanSelection_realLinks_areCleanedInPlace() {
        clean("https://example.com?utm_source=a") shouldBe "https://example.com/"
        clean("Look: https://Example.com/p?utm_source=a.") shouldBe "Look: https://example.com/p."
        clean("example.com/p?utm_source=a") shouldBe "example.com/p"
    }

    @Test
    fun cleanSelection_linkWithNoTrackers_isLeftAsWritten() {
        clean("https://Example.com").shouldBeNull()
        clean("no link").shouldBeNull()
    }
}
