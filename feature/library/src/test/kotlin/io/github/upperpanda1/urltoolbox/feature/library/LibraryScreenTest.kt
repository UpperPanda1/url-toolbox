package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.shouldBe
import okhttp3.OkHttp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/** The screen with its real ViewModel over a library in memory, so what is tested is what a person does. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class LibraryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val now = Clock.systemUTC().instant()
    private val wifi = item("WIFI:S:Cafe;T:WPA;P:secret-word;;", ContentType.WIFI, now).copy(scanCount = 3)
    private val link = item("https://bit.ly/3xYz", ContentType.URL, now.minusSeconds(60), "https://bit.ly/3xYz")

    @Before
    fun setUp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    private fun show(library: FakeLibrary) {
        val engine by lazy { UrlEngineFactory.create() }
        val vm = LibraryParts(library, inspector = { engine }).viewModel()
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                val state by vm.uiState.collectAsState()
                LibraryScreen(
                    state = state,
                    onEvent = vm::onEvent,
                    onOpenSettings = { calls += "settings" },
                    onScan = { calls += "scan" },
                    navigation =
                        ResultNavigation(
                            openLink = { calls.add("open $it") },
                            shorten = { calls += "shorten $it" },
                            check = { calls += "check ${it.text} ${it.trace} ${it.putBack.joinToString()}".trim() },
                            makeCode = { calls += "code $it" },
                        ),
                )
            }
        }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText(text, substring = true).assertExists() }.isSuccess
        }

    private fun waitGone(text: String) =
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText(text).assertDoesNotExist() }.isSuccess
        }

    @Test
    fun list_showsWhatWasScanned_withoutPasswords() {
        show(FakeLibrary(listOf(wifi, link)))
        waitFor("Cafe")

        compose.onNodeWithText("bit.ly").assertIsDisplayed()
        compose.onNodeWithText("Wi-Fi", substring = true).assertIsDisplayed()
        compose.onNodeWithText("3\u00D7", substring = true).assertIsDisplayed()
        compose.onNodeWithText("secret-word", substring = true).assertDoesNotExist()
    }

    @Test
    fun aLabel_isTheTitle_andTheSiteAndTheColourAreStillSaid() {
        show(
            FakeLibrary(
                listOf(link.copy(title = "My bank", labelColor = LabelColor.BLUE), shortLink().copy(title = "Menu")),
            ),
        )
        waitFor("My bank")

        compose.onNodeWithText("bit.ly \u00B7 Link", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Blue label", substring = true).assertExists()
        // Where a short link goes is the last thing to be cut off.
        compose.onNodeWithText("to www.example.org \u00B7 spoo.me/x7Kq2a", substring = true).assertIsDisplayed()
    }

    @Test
    fun swipe_deletes_andUndoBringsTheRowBackInPlace() {
        show(FakeLibrary(listOf(wifi, link)))
        waitFor("Cafe")

        compose.onNodeWithText("Cafe").performTouchInput { swipeLeft() }
        waitGone("Cafe")
        compose.onNodeWithText("Deleted").assertIsDisplayed()

        compose.onNodeWithText("Undo").performClick()
        waitFor("Cafe")
        // Back where it was and not still swiped aside.
        compose.onNodeWithText("Cafe").assertIsDisplayed()
        compose.onNodeWithText("Cafe").performTouchInput { swipeRight() }
        waitGone("Cafe")
    }

    /** TalkBack can't swipe a row, so the row offers the same as an action. */
    @Test
    fun delete_isAlsoAnAccessibilityAction() {
        val library = FakeLibrary(listOf(wifi))
        show(library)
        waitFor("Cafe")

        val actions = compose.onNodeWithText("Cafe").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.single { it.label == "Delete" }.action() }

        waitFor("Nothing saved yet")
        library.stored.value.size shouldBe 0
    }

    @Test
    fun tap_opensTheSameSheet_andDeleteInIt() {
        show(FakeLibrary(listOf(wifi)))
        waitFor("Cafe")

        compose.onNodeWithText("Cafe").performClick()
        waitFor("Copy password")
        compose.onNodeWithText("Delete").performScrollTo().performClick()

        waitFor("Nothing saved yet")
        compose.onNodeWithText("Copy password").assertDoesNotExist()
    }

    @Test
    fun anOldLink_canBeTraced() {
        show(FakeLibrary(listOf(link)))
        waitFor("bit.ly")

        compose.onNodeWithText("bit.ly").performClick()
        waitFor("Can't tell yet")
        compose.onNodeWithText("Trace redirects").performScrollTo().performClick()

        calls shouldBe listOf("check https://bit.ly/3xYz true")
        // Back in the Library, the list shows and not the sheet again.
        waitGone("Can't tell yet")
    }

    @Test
    fun emptyLibrary_leadsToTheScanner() {
        show(FakeLibrary(emptyList()))
        waitFor("Nothing saved yet")

        compose.onNodeWithText("Scan a code").performClick()

        calls shouldBe listOf("scan")
    }

    /** The app knows where its own link goes, so it never says "Can't tell yet" about it. */
    @Test
    fun aShortLinkMadeHere_saysWhereItGoes() {
        show(FakeLibrary(listOf(shortLink(at = now))))
        waitFor("spoo.me/x7Kq2a")
        compose.onNodeWithText("Short link \u00B7 to www.example.org", substring = true).assertIsDisplayed()

        compose.onNodeWithText("spoo.me/x7Kq2a").performClick()
        waitFor("Goes to")
        compose.onNodeWithText("Can't tell yet").assertDoesNotExist()
        compose.onNodeWithText("Deleting it here doesn't turn the link off.").assertExists()
        compose.onNodeWithText("Made ", substring = true).assertExists()

        compose.onNodeWithText("Delete").performScrollTo().performClick()
        waitFor("Nothing saved yet")
    }

    @Test
    fun aShortLinkWithoutADestination_stillOpens() {
        show(FakeLibrary(listOf(shortLink(longUrl = null, at = now))))
        waitFor("spoo.me/x7Kq2a")

        compose.onNodeWithText("spoo.me/x7Kq2a").performClick()
        waitFor("Can't tell yet")
    }

    @Test
    fun aScannedLink_canBeShortened_andTheSheetCloses() {
        val site = item("https://example.org/a?utm_source=x", ContentType.URL, now, "https://example.org/a")
        show(FakeLibrary(listOf(site)))
        waitFor("example.org")

        compose.onNodeWithText("example.org").performClick()
        waitFor("Looks okay")
        compose.onNodeWithText("Shorten").performScrollTo().performClick()

        calls shouldBe listOf("shorten https://example.org/a")
        waitGone("Looks okay")
    }

    /** With a tracking part put back on purpose, that is where the short link goes, and the sheet must say so. */
    @Test
    fun aShortLinkWithAPartPutBack_showsItsRealDestination() {
        show(FakeLibrary(listOf(shortLink(longUrl = "https://example.org/a?utm_campaign=xmas", at = now))))
        waitFor("spoo.me/x7Kq2a")

        compose.onNodeWithText("spoo.me/x7Kq2a").performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("utm_campaign", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** What is checked is the place the short link goes to; about the short link itself there is nothing to say. */
    @Test
    fun aShortLinkToAWorryingPlace_saysWhy() {
        show(FakeLibrary(listOf(shortLink(longUrl = "https://paypa1.com/login", at = now, verdict = Verdict.DANGER))))
        waitFor("spoo.me/x7Kq2a")

        compose.onNodeWithText("spoo.me/x7Kq2a").performClick()

        waitFor("Looks like paypal.com")
    }

    /** Beside the scanned one it was made from; its password is nowhere, on screen or read aloud. */
    @Test
    fun aCodeMadeHere_isARowOfItsOwn_andOpensAsTheCode() {
        val made = madeCode(wifi.content, ContentType.WIFI, now.minusSeconds(60))
        show(FakeLibrary(listOf(wifi, made)))
        waitFor("QR code \u00B7 Wi-Fi")
        compose.onAllNodesWithText("Cafe").fetchSemanticsNodes().size shouldBe 2

        compose.onNodeWithText("QR code \u00B7 Wi-Fi", substring = true).performClick()

        waitFor("Save picture")
        compose.onNodeWithContentDescription("QR code: Wi-Fi \u00B7 Cafe").assertExists()
        compose.onNodeWithText("Made ", substring = true).assertExists()
        compose.onNodeWithText("Copy password").assertDoesNotExist()
        compose.onNodeWithText("secret-word", substring = true).assertDoesNotExist()

        compose.onNodeWithText("Delete").performScrollTo().performClick()
        waitGone("Save picture")
        compose.onNodeWithText("Cafe").assertIsDisplayed()
    }

    @Test
    fun aCodeMadeOfAWorryingLink_showsTheWarningFirst() {
        show(FakeLibrary(listOf(madeCode("https://paypa1.com/login", ContentType.URL, now))))
        waitFor("QR code \u00B7 Link")

        compose.onNodeWithText("QR code \u00B7 Link", substring = true).performClick()

        waitFor("Looks like paypal.com")
        compose.onNodeWithText("Save picture").assertExists()
    }

    @Test
    fun aScannedCode_canBeMadeAgain_andTheSheetCloses() {
        show(FakeLibrary(listOf(wifi)))
        waitFor("Cafe")

        compose.onNodeWithText("Cafe").performClick()
        waitFor("Make QR code")
        compose.onNodeWithText("Make QR code").performScrollTo().performClick()

        calls shouldBe listOf("code ${wifi.content}")
        waitGone("Make QR code")
    }

    @Test
    fun search_followsTheTyping_saysWhy_andTheCrossEmptiesIt() {
        val recipe =
            item("https://www.example.org/spring/lemon", ContentType.URL, now, "https://www.example.org/spring/lemon")
        val tagged = item("Table 12", at = now).copy(tags = listOf(Tag(1, "lemonade")))
        show(FakeLibrary(listOf(recipe, tagged, link, wifi.copy(content = "WIFI:S:Home;T:WPA;P:lemon;;"))))
        waitFor("Home")

        compose.onNodeWithTag("library_search").performTextInput("lemon")
        waitGone("Home")
        waitGone("bit.ly")
        compose.onNodeWithText("/spring/lemon \u00B7 Link", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Tag: lemonade \u00B7 Text", substring = true).assertIsDisplayed()

        compose.onNodeWithTag("library_search").performTextInput("x")
        waitFor("Nothing found")
        compose.onNodeWithText("Search looks for the beginning of words.").assertIsDisplayed()

        compose.onNodeWithContentDescription("Clear").performClick()
        waitFor("Home")
        compose.onNodeWithTag("library_search").performImeAction()
    }

    @Test
    fun aKeptLink_opensAsItWasKept_andSaysWhen() {
        show(FakeLibrary(listOf(keptLink("https://www.example.org/a?utm_source=mine", now))))
        waitFor("www.example.org")

        compose.onNodeWithText("www.example.org").performClick()
        waitFor("Saved ")
        compose.onNodeWithText("An earlier check", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Open").performScrollTo().performClick()

        calls shouldBe listOf("open https://www.example.org/a?utm_source=mine")
        compose.onNodeWithText("Scanned ", substring = true).assertDoesNotExist()
    }

    /** VirusTotal had said so. Offline this link looks fine, and would have a filled "Open". */
    @Test
    fun aKeptLinkWithAWarning_stillHasIt_andLeadsToAnotherLook() {
        show(FakeLibrary(listOf(keptLink("https://www.example.org/a", now, Verdict.DANGER))))
        waitFor("www.example.org")

        compose.onNodeWithText("www.example.org").performClick()
        waitFor("An earlier check found this.")
        compose.onNodeWithText("Open anyway").assertExists()
        compose.onNodeWithText("Open").assertDoesNotExist()
        compose.onNodeWithText("See in Check").performScrollTo().performClick()

        calls shouldBe listOf("check https://www.example.org/a false")
    }

    /** The part that was put back stays in on the way to Check, or Check would show another link, "Not saved". */
    @Test
    fun aKeptLinkWithAPartPutBack_goesToCheckWithIt() {
        show(FakeLibrary(listOf(keptLink("https://www.example.org/a?utm_source=mine", now))))
        waitFor("www.example.org")

        compose.onNodeWithText("www.example.org").performClick()
        waitFor("See in Check")
        compose.onNodeWithText("See in Check").performScrollTo().performClick()

        calls shouldBe listOf("check https://www.example.org/a?utm_source=mine false utm_source")
    }

    /** Scanned, and VirusTotal asked in Check afterwards. */
    @Test
    fun aScanWithALaterWarning_hasItOnItsSheet() {
        val scan = item("https://www.example.org/b", ContentType.URL, now).copy(verdict = Verdict.DANGER)
        show(FakeLibrary(listOf(scan)))
        waitFor("www.example.org")

        compose.onNodeWithText("www.example.org").performClick()

        waitFor("An earlier check found this.")
    }

    @Test
    fun keptLinks_areAKindOfTheirOwn() {
        show(FakeLibrary(listOf(wifi, keptLink("https://www.example.org/a", now))))
        waitFor("Kind: Everything")

        compose.onNodeWithContentDescription("Show Kind: Everything").performClick()
        compose.onNodeWithText("Checked links").performClick()

        waitGone("Cafe")
        compose.onNodeWithText("Kind: Checked links").assertIsDisplayed()
        compose.onNodeWithText("www.example.org").assertIsDisplayed()
    }

    /** Whoever only scans has one kind, and never sees the card. */
    @Test
    fun kind_isOfferedOnlyWhenThereIsAChoice() {
        val library = FakeLibrary(listOf(wifi, link))
        show(library)
        waitFor("Cafe")
        compose.onNodeWithText("Kind: Everything").assertDoesNotExist()

        library.stored.value += shortLink(at = now)
        waitFor("Kind: Everything")
        compose.onNodeWithContentDescription("Show Kind: Everything").performClick()
        compose.onNodeWithText("QR codes").assertDoesNotExist()
        compose.onNodeWithText("Short links").performClick()

        waitGone("Cafe")
        compose.onNodeWithText("Kind: Short links").assertIsDisplayed()
        compose.onNodeWithText("spoo.me/x7Kq2a").assertIsDisplayed()
    }
}
