package io.github.upperpanda1.urltoolbox.feature.shortener

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.data.ShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.ShortenLink
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/** The flow in ui-build-plan.md §6.2 on the real ViewModel, with only the services made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h1100dp")
class ShortenScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sent = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private val checked = mutableListOf<ToCheck>()
    private var answer: ShortenOutcome = ShortenOutcome.Made("https://spoo.me/x7Kq2a")
    private val pending = PendingShortenInput()
    private lateinit var keys: ApiKeyStore
    private var keysOpened = 0
    private var gate: CompletableDeferred<Unit>? = null
    private val clipboard =
        ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)

    @Before
    fun setUp() {
        initOkHttpForTests()
        val settings =
            SettingsRepository(
                PreferenceDataStoreFactory.create(scope = storeScope, produceFile = {
                    folder.root.resolve("s.preferences_pb")
                }),
            )
        keys = ApiKeyStore.of(MadeUpBox(), storeScope) { folder.root.resolve("k.preferences_pb") }
        val engine = UrlEngineFactory.create()
        val shorten =
            ShortenLink({ service, link, ending, _ ->
                sent += listOfNotNull(service.host, link, ending).joinToString(" ")
                gate?.await()
                answer
            }, NoStorage, keys::read)
        val vm =
            ShortenViewModel(
                ReadLink({ engine }, Dispatchers.Default),
                shorten,
                ServiceChoice(settings, keys, Clock.systemUTC()),
                pending,
                SavedStateHandle(),
            )
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                ShortenRoute(
                    onOpenSettings = {},
                    onOpenKeys = { keysOpened++ },
                    navigation = ResultNavigation({ opened.add(it) }, {}, { checked += it }, {}),
                    header = {},
                    viewModel = vm,
                )
            }
        }
    }

    @After
    fun tearDown() = storeScope.cancel()

    /** "Shorten" on a result, while this half of the tab was left with its field open. */
    @Test
    fun aLinkFromAResult_foldsAFieldThatWasLeftOpen() {
        compose.onNodeWithTag("link_input").performClick()
        compose.onNodeWithTag("link_input").performTextInput("https://example.com/")
        compose.waitForIdle()
        compose.onNodeWithText("Edit").assertDoesNotExist()

        pending.offer("https://example.org/shared")

        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("Edit").assertExists() }.isSuccess }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun paste(text: String) {
        clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
        compose.onNodeWithText("Paste").performClick()
    }

    private fun pasteLemon() {
        paste("https://www.example.org/lemon")
        waitFor("Shorten \u00B7 sends to spoo.me")
    }

    private fun choose(service: String) {
        compose.onNodeWithContentDescription("Show Service").performClick()
        compose.onNodeWithText(service).performClick()
        compose.onNodeWithContentDescription("Hide Service").performClick()
    }

    /** From "needs your own key" to a link in the account, with the way to the keys where it is needed. */
    @Test
    fun tly_asksForAKey_andThenShortens() {
        pasteLemon()
        choose("t.ly")
        waitFor("t.ly needs your own key")
        compose.onNodeWithTag("shorten_send").assertDoesNotExist()
        compose.onNodeWithText("Add key").performClick()
        keysOpened shouldBe 1

        runBlocking { keys.save(KeyOwner.T_LY, ApiKey.of("made-up-key-1")!!) }
        waitFor("Shorten \u00B7 sends to t.ly")
        compose.onNodeWithText("With your key.", substring = true).assertIsDisplayed()
        answer = ShortenOutcome.KeyRefused
        compose.onNodeWithTag("shorten_send").performClick()
        waitFor("Short links are public")
        compose.onNodeWithText("You can manage it later on t.ly.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Shorten").performClick()
        waitFor("t.ly didn't accept your key")
        compose.onNodeWithText("Change key").performClick()
        keysOpened shouldBe 2

        answer = ShortenOutcome.Made("https://t.ly/x7K")
        compose.onNodeWithTag("shorten_send").performClick()
        waitFor("Short links are public. You can manage this one on t.ly.")
    }

    /** Copy, their website, paste back, and the app itself asks nobody. */
    @Test
    fun smartLnks_thereAndBack() {
        pasteLemon()
        choose("smartlnks.com")
        waitFor("Copy and open smartlnks.com")
        compose.onNodeWithText("Copy and open smartlnks.com").performClick()

        waitFor("Your link is copied")
        opened shouldContainExactly listOf("https://smartlnks.com/")
        compose.waitUntil(5_000) {
            clipboard.primaryClip
                ?.getItemAt(0)
                ?.text
                ?.toString() == "https://www.example.org/lemon"
        }
        // Pasted without having shortened it.
        compose.onNodeWithText("Paste").performClick()
        waitFor("That is the long link.")
        compose.onNodeWithText("Save to Library").assertDoesNotExist()

        paste("https://smartlnks.com/x7K")
        waitFor("Save to Library")
        compose.onNodeWithText("Save to Library").performClick()
        waitFor("Shortened")
        compose.onNodeWithText("Saved to Library").assertExists()
        compose.onNodeWithText("Short links are public.").assertExists()
        sent.shouldBeEmpty()
    }

    /** The first time ever: paste, one tap, the note, the link. */
    @Test
    fun pasteShortenAgree_givesTheLink_thenItIsOneTap() {
        pasteLemon()
        sent.shouldBeEmpty()

        compose.onNodeWithText("Shorten \u00B7 sends to spoo.me").performClick()
        waitFor("Short links are public")
        sent.shouldBeEmpty()
        compose.onNodeWithText("Shorten").performClick()

        waitFor("Shortened")
        sent shouldContainExactly listOf("spoo.me https://www.example.org/lemon")
        compose.onNodeWithText("Saved to Library").assertIsDisplayed()
        compose.onNodeWithText("Copy").performClick()
        compose.waitUntil(5_000) {
            clipboard.primaryClip
                ?.getItemAt(0)
                ?.text
                ?.toString() == "https://spoo.me/x7Kq2a"
        }

        compose.onNodeWithText("Shorten another").performClick()
        waitFor("Paste a long link to make it short.")
        paste("https://example.net/")
        waitFor("Shorten \u00B7 sends to spoo.me")
        compose.onNodeWithText("Shorten \u00B7 sends to spoo.me").performClick()
        waitFor("Shortened")
        compose.onNodeWithText("Short links are public").assertDoesNotExist()
        sent.size.let { check(it == 2) }
    }

    @Test
    fun choosingAService_changesWhatTheButtonNames() {
        pasteLemon()

        compose.onNodeWithContentDescription("Show Service").performClick()
        // The name and the line under it are one choice, big enough to tap.
        compose.onNodeWithText("is.gd").performClick()
        waitFor("Shorten \u00B7 sends to is.gd")
        compose.onNodeWithText("is.gd").assertIsSelected().assertHeightIsAtLeast(48.dp)

        compose.onNodeWithText("tinyurl.com").performClick()
        waitFor("Shorten \u00B7 sends to tinyurl.com")
        compose.onNodeWithText("Custom ending").assertDoesNotExist()
        sent.shouldBeEmpty()
    }

    @Test
    fun anEndingThatDoesNotFit_replacesTheButtonWithTheRule() {
        pasteLemon()
        compose.onNodeWithContentDescription("Show Custom ending").performClick()

        compose.onNodeWithTag("shorten_ending").performTextInput("a!")
        waitFor("That ending doesn't fit spoo.me. It takes 3 to 16 letters, digits, - or _.")
        compose.onNodeWithTag("shorten_send").assertDoesNotExist()

        compose.onNodeWithTag("shorten_ending").performTextReplacement("lemon")
        waitFor("Shorten \u00B7 sends to spoo.me")
        compose.onNodeWithText("Shorten \u00B7 sends to spoo.me").performClick()
        waitFor("Short links are public")
        compose.onNodeWithText("Shorten").performClick()
        waitFor("Shortened")
        sent shouldContainExactly listOf("spoo.me https://www.example.org/lemon lemon")
    }

    @Test
    fun aShortLink_isOnlyTraced() {
        paste("https://bit.ly/3xYz")
        waitFor("This link is already short")

        compose.onNodeWithTag("shorten_send").assertDoesNotExist()
        compose.onNodeWithText("Trace redirects \u00B7 contacts bit.ly").performClick()

        checked shouldContainExactly listOf(ToCheck("https://bit.ly/3xYz", trace = true, oneLink = true))
        sent.shouldBeEmpty()
    }

    @Test
    fun sending_canBeCancelled_andIsAnnounced() {
        gate = CompletableDeferred()
        pasteLemon()
        compose.onNodeWithTag("shorten_send").performClick()
        waitFor("Short links are public")
        compose.onNodeWithText("Shorten").performClick()

        waitFor("Sending to spoo.me\u2026")
        compose.onNodeWithText("Sending to spoo.me\u2026").assert(isAnnounced)
        compose.onNodeWithText("Cancel").performClick()

        waitFor("Shorten \u00B7 sends to spoo.me")
    }

    @Test
    fun aProblem_isAnnounced_andTheButtonStays() {
        answer = ShortenOutcome.Unreachable(timedOut = false)
        pasteLemon()
        compose.onNodeWithTag("shorten_send").performClick()
        waitFor("Short links are public")
        compose.onNodeWithText("Shorten").performClick()

        waitFor("We couldn't reach spoo.me. Check your connection.")
        compose.onNodeWithTag("shorten_problem").assert(isAnnounced)
        compose.onNodeWithTag("shorten_send").assertIsDisplayed()
    }

    /** The line at the top is what the service gets, also after a part was put back. */
    @Test
    fun theFoldedLine_isWhatWillBeSent() {
        paste("See https://shop.example.com/sale?utm_source=mail")
        waitFor("https://shop.example.com/sale")

        compose.onNodeWithContentDescription("Put back utm_source").performClick()
        waitFor("https://shop.example.com/sale?utm_source=mail")
    }

    @Test
    fun typingALink_foldsOnceTheKeyboardIsDone() {
        compose.onNodeWithTag("link_input").performTextInput("https://example.net/")
        waitFor("Shorten \u00B7 sends to spoo.me")
        compose.onNodeWithTag("link_input").performImeAction()
        compose.waitForIdle()
        compose.onNodeWithTag("link_input_folded").assertIsDisplayed()
    }

    private val isAnnounced =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private object NoStorage : ShortLinkRepository {
        override suspend fun save(link: NewShortLink) =
            SavedItem(
                1,
                ItemKind.SHORT_LINK,
                link.shortUrl,
                ContentType.URL,
                null,
                link.verdict,
                null,
                ItemSource.SHORTENER,
                1,
                0,
                0,
            )

        override suspend fun find(
            service: ShortenerId,
            longUrl: String,
        ): SavedItem? = null
    }

    /** The address in front of the field isn't read with it, and is hidden while the field is empty. */
    @Test
    fun theEndingField_saysWhatItComesAfter() {
        pasteLemon()
        compose.onNodeWithContentDescription("Show Custom ending").performClick()

        compose.onNodeWithTag("shorten_ending").assertContentDescriptionContains("Ending, after spoo.me/")
    }
}
