package io.github.upperpanda1.urltoolbox.entry

import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class EntryRouterTest {
    private fun route(
        kind: IncomingKind,
        text: String? = null,
        readOnly: Boolean = false,
    ) = EntryRouter.route(IncomingIntent(kind, text, readOnly))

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
    fun route_hugeText_isCutToTheEngineLimit() {
        val huge = "x".repeat(MAX_INPUT_CHARS + 50)

        (route(IncomingKind.SHARE, huge) as EntryRequest.Check).text.length shouldBe MAX_INPUT_CHARS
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

class CleanSelectionTest {
    @Test
    fun cleanSelection_replacesTheLinkInsideTheSelection() {
        cleanSelection(
            "see https://a.example/p?utm_source=x ok",
            "https://a.example/p?utm_source=x",
            "https://a.example/p",
        ) shouldBe
            "see https://a.example/p ok"
    }

    @Test
    fun cleanSelection_linkNotWrittenAsInTheSelection_isNull() {
        // With an assumed scheme the engine's link isn't in the text, so nothing is replaced.
        cleanSelection(
            "a.example/p?utm_source=x",
            "https://a.example/p?utm_source=x",
            "https://a.example/p",
        ).shouldBeNull()
    }

    @Test
    fun cleanSelection_nothingRemoved_isNull() {
        cleanSelection("https://a.example/", "https://a.example/", "https://a.example/").shouldBeNull()
    }
}
