package io.github.upperpanda1.urltoolbox.feature.check

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class CheckScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val traced = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private val shortened = mutableListOf<String>()
    private val made = mutableListOf<String>()
    private var browserAvailable = true
    private var keysOpened = 0
    private val scanners = MadeUpScanners()
    private val library = KeptInMemory()
    private val keys by lazy { keysIn(folder.root, storeScope) }
    private val pending = PendingCheckInput()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clipboard get() = context.getSystemService(ClipboardManager::class.java)

    @Before
    fun setUp() {
        initOkHttpForTests()
        val tracer =
            object : TraceRunner {
                override fun trace(url: String): Flow<TraceEvent> {
                    traced += url
                    return emptyFlow()
                }

                override fun usesProxy(url: String) = false
            }
        val settings =
            SettingsRepository(
                PreferenceDataStoreFactory.create(scope = storeScope, produceFile = {
                    folder.root.resolve("s.preferences_pb")
                }),
            )
        val engine = UrlEngineFactory.create()
        val vm =
            CheckViewModel(
                OfflineCheck({ engine }, Dispatchers.Default),
                tracer,
                scanners.scan(keys),
                LinkAge(MadeUpRegister()),
                KeepLink(library),
                settings,
                pending,
                SavedStateHandle(),
            )
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                CheckRoute(
                    onOpenSettings = {},
                    onOpenLink = {
                        opened += it
                        browserAvailable
                    },
                    onShorten = { shortened += it },
                    onMakeCode = { made += it },
                    onOpenKeys = { keysOpened++ },
                    organise = { Text("Organise item $it") },
                    viewModel = vm,
                )
            }
        }
    }

    @After
    fun tearDown() = storeScope.cancel()

    /** Left while typing, for the browser say, and back with a shared link: the answer shows, not the keyboard. */
    @Test
    fun aSharedLink_foldsAFieldThatWasLeftOpen() {
        compose.onNodeWithTag("link_input").performClick()
        compose.onNodeWithTag("link_input").performTextInput("https://example.com/")
        compose.waitForIdle()
        compose.onNodeWithText("Edit").assertDoesNotExist()

        pending.offer(ToCheck("https://example.org/shared"))

        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("Edit").assertExists() }.isSuccess }
    }

    /** Scrolled down to Save, and then another link is shared: a "Danger" must not be out of sight above. */
    @Test
    fun aSharedLink_isShownFromTheTop() {
        type("http://shop.example.com:8080/a?utm_source=x&utm_medium=y&utm_campaign=z&fbclid=1&gclid=2")
        compose.onNodeWithText("Not saved").performScrollTo()
        compose.onNodeWithTag("check_card").assertIsNotDisplayed()

        pending.offer(ToCheck("https://paypa1.com/a?utm_source=x&utm_medium=y&utm_campaign=z&fbclid=1&gclid=2"))

        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("Danger").assertExists() }.isSuccess }
        compose.onNodeWithText("Danger").assertIsDisplayed()
    }

    private fun type(text: String) {
        compose.onNodeWithTag("link_input").performTextInput(text)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("check_card").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTextCount("No link found in that text.") > 0
        }
    }

    @Test
    fun typing_aLink_showsAVerdict() {
        type("http://example.com/")

        compose.onNodeWithText("Careful").assertIsDisplayed()
        compose.onNodeWithText("Uses plain HTTP").assertIsDisplayed()
    }

    @Test
    fun typing_noLink_saysSo() {
        type("hello there")

        compose.onNodeWithText("No link found in that text.").assertIsDisplayed()
    }

    @Test
    fun paste_fillsTheFieldFromTheClipboard() {
        clipboard.setPrimaryClip(ClipData.newPlainText(null, "https://example.org/pasted"))

        compose.onNodeWithText("Paste").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Looks okay") > 0 }

        compose.onNodeWithText("Looks okay").assertIsDisplayed()
    }

    @Test
    fun copy_putsTheCleanedLinkOnTheClipboard() {
        type("https://example.com/p?id=1&utm_source=mail")

        compose.onNodeWithText("Copy").performClick()
        compose.waitForIdle()

        clipboard.primaryClip!!
            .getItemAt(0)
            .text
            .toString() shouldBe "https://example.com/p?id=1"
    }

    @Test
    fun open_handsTheCleanedLinkOn() {
        type("https://example.com/p?utm_source=mail")

        compose.onNodeWithText("Open").performClick()

        opened shouldBe listOf("https://example.com/p")
    }

    @Test
    fun open_noBrowser_offersToCopyInstead() {
        browserAvailable = false
        type("https://example.com/p?utm_source=mail")

        compose.onNodeWithText("Open").performClick()
        compose.onNodeWithText("No browser found. Copy the link instead?").assertIsDisplayed()
        compose.onAllNodesWithText("Copy").onLast().performClick()
        compose.waitUntil(5_000) { clipboard.primaryClip != null }

        clipboard.primaryClip!!
            .getItemAt(0)
            .text
            .toString() shouldBe "https://example.com/p"
    }

    @Test
    fun putBack_restoresOnePart() {
        type("https://example.com/?utm_source=a&utm_medium=b")

        compose.onNodeWithText("Cleaned (2 removed)").performScrollTo()
        compose.onNodeWithContentDescription("Put back utm_source").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Cleaned (1 removed)") > 0 }
        compose.onNodeWithText("Copy").performClick()
        compose.waitForIdle()

        clipboard.primaryClip!!
            .getItemAt(0)
            .text
            .toString() shouldBe "https://example.com/?utm_source=a"
    }

    @Test
    fun section_canBeFoldedAndOpened() {
        type("https://example.com/?utm_source=a")

        compose.onNodeWithContentDescription("Hide Cleaned (1 removed)").performScrollTo().performClick()
        compose.onNodeWithText("utm_source = a").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show Cleaned (1 removed)").performClick()
        compose.onNodeWithText("utm_source = a").assertExists()

        compose.onNodeWithContentDescription("Hide Where it goes").performScrollTo().performClick()
        compose.onNodeWithText("Trace redirects").assertDoesNotExist()
    }

    @Test
    fun severalLinks_theWorstIsShown_andAnotherCanBeChosen() {
        type("https://example.com/ and https://paypa1.com/")

        compose.onNodeWithText("2 links in this text").assertIsDisplayed()
        compose.onNodeWithText("Danger").assertIsDisplayed()
        compose.onNode(hasText("example.com") and isSelectable()).assertIsNotSelected().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Looks okay") > 0 }

        compose.onNode(hasText("example.com") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("Danger").assertDoesNotExist()
    }

    /** In Cyrillic letters the name looks exactly like apple.com, so the list shows how it is really written. */
    @Test
    fun severalLinks_copiedName_isListedAsWritten() {
        type("https://example.com/ and https://\u0430\u0440\u0440\u04CF\u0435.com/")

        compose.onNodeWithText("xn--80ak6aa92e.com").assertIsDisplayed()
        compose.onNodeWithText("\u0430\u0440\u0440\u04CF\u0435.com").assertDoesNotExist()
    }

    @Test
    fun result_foldsTheFieldUntilEditIsTapped() {
        clipboard.setPrimaryClip(ClipData.newPlainText(null, "https://example.org/pasted"))
        compose.onNodeWithText("Paste").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("link_input_folded").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("link_input").assertDoesNotExist()

        compose.onNodeWithTag("link_input_folded").performClick()

        compose.onNodeWithTag("link_input").assertIsFocused().performTextInput("x")
        compose.waitForIdle()
        // Still the field: it must not fold away under someone's fingers.
        compose.onNodeWithTag("link_input").assertIsDisplayed()
    }

    @Test
    fun reason_isReadWithItsWeight() {
        type("http://example.com/")

        compose
            .onNode(hasText("Uses plain HTTP") and hasContentDescription("Warning"))
            .assertExists()
    }

    @Test
    fun trace_firstTime_asksAndCancelContactsNothing() {
        type("https://bit.ly/abc")

        compose.onNodeWithText("Trace redirects").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Tracing visits the link") > 0 }
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Tracing visits the link").assertDoesNotExist()
        traced.shouldBeEmpty()
    }

    @Test
    fun dangerousScheme_hasNoOpen() {
        type("javascript:alert(1)")

        compose.onNodeWithText("Danger").assertIsDisplayed()
        compose.onNodeWithText("Copy as text").assertIsDisplayed()
        compose.onNodeWithText("Open").assertDoesNotExist()
        compose.onNodeWithText("Open anyway").assertDoesNotExist()
        compose.onNodeWithText("Share").assertDoesNotExist()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String) =
        onAllNodes(
            androidx.compose.ui.test
                .hasText(text),
        ).fetchSemanticsNodes().size

    @Test
    fun shorten_handsOverTheLinkAsShown_andOnlyWhereItCanWork() {
        type("https://shop.example.com/a?utm_source=x&id=1")
        compose.onNodeWithText("Shorten").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Put back utm_source").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTextCount("Put back") == 0
        }
        compose.onNodeWithText("Shorten").performScrollTo().performClick()

        compose.onNodeWithText("Make QR code").performClick()

        shortened shouldBe
            listOf("https://shop.example.com/a?id=1", "https://shop.example.com/a?utm_source=x&id=1")
        made shouldBe listOf("https://shop.example.com/a?utm_source=x&id=1")
    }

    @Test
    fun shorten_isNotOfferedForAShortLink() {
        type("https://bit.ly/3xYz")

        compose.onNodeWithText("Shorten").assertDoesNotExist()
        compose.onNodeWithText("Make QR code").assertExists()
    }

    /** The word belongs to the buttons above it: same left edge, and close below them, but still easy to tap. */
    @Test
    fun shorten_linesUpWithTheButtons() {
        type("https://shop.example.com/a")

        val open = compose.onNodeWithText("Open").getUnclippedBoundsInRoot()
        val word = compose.onNodeWithText("Shorten", useUnmergedTree = true).getUnclippedBoundsInRoot()
        word.left shouldBe open.left
        (word.top - open.bottom).value shouldBeLessThanOrEqual 20f
        compose.onNodeWithText("Shorten").assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun save_thenTheLibrarysCardIsThere_andTheLineSaysSo() {
        type("https://shop.example.com/a?utm_source=x&id=1")
        compose.onNodeWithText("Not saved").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Organise item 1").assertDoesNotExist()

        compose.onNodeWithText("Save").performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Saved to Library") == 1 }
        library.kept.value.keys shouldBe setOf("https://shop.example.com/a?id=1")
        compose.onNodeWithText("Organise item 1").assertExists()
        compose.onNodeWithText("Save").assertDoesNotExist()
        compose.onNodeWithText("Not saved").assertDoesNotExist()
    }

    @Test
    fun save_onAFullPhone_saysWhy() {
        library.full = true
        type("https://shop.example.com/a")
        compose.onNodeWithText("Save").performScrollTo().performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithTextCount("Couldn't save it. The phone may be full.") == 1
        }
        compose.onNodeWithText("Not saved").assertExists()
    }

    /** As it has no "Copy link" and no "Make QR code". */
    @Test
    fun save_isNotOfferedForALinkThatCanRunCode() {
        type("javascript:alert(1)")

        compose.onNodeWithText("Copy as text").assertExists()
        compose.onNodeWithText("Save").assertDoesNotExist()
        compose.onNodeWithText("Not saved").assertDoesNotExist()
    }
}
