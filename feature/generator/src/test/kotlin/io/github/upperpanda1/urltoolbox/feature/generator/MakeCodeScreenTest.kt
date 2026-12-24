package io.github.upperpanda1.urltoolbox.feature.generator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.MadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.NewMadeCode
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The flow in ui-build-plan.md §7.2 on the real ViewModel and engine; only the database is made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h1100dp")
class MakeCodeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stored = mutableListOf<Pair<String, QrLook>>()
    private val pending = PendingCodeInput()
    private var phoneFull = false
    private val clipboard =
        ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)

    private val codes =
        object : MadeCodeRepository {
            override suspend fun save(code: NewMadeCode): SavedItem? {
                if (phoneFull) return null
                stored += code.text to code.look
                return SavedItem(
                    1,
                    ItemKind.GENERATED,
                    code.text,
                    code.type,
                    null,
                    code.verdict,
                    null,
                    ItemSource.GENERATOR,
                    1,
                    0,
                    0,
                )
            }
        }

    @Before
    fun setUp() {
        initOkHttpForTests()
        val file = folder.root.resolve("s.preferences_pb")
        val settings =
            SettingsRepository(PreferenceDataStoreFactory.create(scope = storeScope, produceFile = { file }))
        val engine = UrlEngineFactory.create()
        val vm =
            MakeCodeViewModel(
                ReadCodeText({ engine }, Dispatchers.Default),
                codes,
                settings,
                pending,
                SavedStateHandle(),
                Dispatchers.Default,
            )
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) { MakeCodeRoute(onOpenSettings = {}, header = {}, viewModel = vm) }
        }
    }

    @After
    fun tearDown() = storeScope.cancel()

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForCode(caption: String) =
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("QR code: $caption").fetchSemanticsNodes().isNotEmpty()
        }

    private fun paste(text: String) {
        clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
        compose.onNodeWithText("Paste").performClick()
    }

    @Test
    fun paste_look_save_another() {
        paste("https://www.example.org/lemon")
        waitForCode("https://www.example.org/lemon")
        compose.onNodeWithText("Not saved").assertIsDisplayed()

        compose.onNodeWithContentDescription("Show Look").performClick()
        compose.onNodeWithText("Classic").assertIsSelected()
        // The name and the line under it are one choice, big enough to tap.
        compose.onNodeWithText("Candy").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(5_000) {
            compose
                .onAllNodes(hasText("Candy") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("Classic").assertIsNotSelected()

        compose.onNodeWithText("Save to Library").performScrollTo().performClick()
        waitFor("Saved to Library")
        stored shouldContainExactly listOf("https://www.example.org/lemon" to QrLook.CANDY)

        compose.onNodeWithText("Make another").performScrollTo().performClick()
        waitFor("Type or paste something to make a QR code.")
        compose.onNodeWithTag("code_square").assertDoesNotExist()
    }

    /** No button makes the code: it is there while the keyboard still is. */
    @Test
    fun typing_isEnough_andAnEnterIsPartOfTheText() {
        compose.onNodeWithTag("link_input").performTextInput("Table 12\nWindow")

        waitForCode("Table 12")
        compose.onNodeWithTag("link_input").assertIsDisplayed()
        compose.onNodeWithTag("link_input").performTextReplacement("Table 13")
        waitForCode("Table 13")
    }

    @Test
    fun putBack_changesTheCode() {
        paste("https://shop.example.com/sale?utm_source=mail")
        waitForCode("https://shop.example.com/sale")

        compose.onNodeWithText("Put back").performClick()

        waitForCode("https://shop.example.com/sale?utm_source=mail")
    }

    /** From a result: the folded field names it, and the password is nowhere, on screen or read aloud. */
    @Test
    fun aWifiCodeFromAResult_showsItsNameAndNoPassword() {
        pending.offer("WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;")

        waitForCode("Wi-Fi \u00B7 Cafe Pixel")
        compose.onNodeWithText("Wi-Fi \u00B7 Cafe Pixel").assertIsDisplayed()
        compose
            .onAllNodes(hasText("lemon", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .shouldBeEmpty()
    }

    /** The field was left open: what is handed over must fold it, or its password would stand there. */
    @Test
    fun aHandedOverCode_foldsAFieldThatWasBeingTypedIn() {
        compose.onNodeWithTag("link_input").performTextInput("Table 12")
        waitForCode("Table 12")

        pending.offer("WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;")

        waitForCode("Wi-Fi \u00B7 Cafe Pixel")
        compose.onNodeWithTag("link_input_folded").assertIsDisplayed()
        compose.onAllNodesWithText("lemon", substring = true).fetchSemanticsNodes().shouldBeEmpty()
    }

    /** The code leads somewhere else than what was typed, so the screen says so. */
    @Test
    fun aLinkTakenOutOfARedirect_saysSo() {
        compose.onNodeWithTag("link_input").performTextInput("https://www.google.com/url?q=https://example.org/a")

        waitForCode("https://example.org/a")
        compose.onNodeWithText("Taken out of a redirect through www.google.com").assertIsDisplayed()
    }

    @Test
    fun tooLong_saysSo_withoutACode() {
        paste("a".repeat(2_400))

        waitFor("This is too long for a QR code.")
        compose
            .onNodeWithText("This is too long for a QR code.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("code_square").assertDoesNotExist()
        compose.onNodeWithText("Save to Library").assertDoesNotExist()
        // Open, so that the text can be made shorter.
        compose.onNodeWithTag("link_input").assertIsDisplayed()
    }

    private fun choose(kind: String) {
        compose.onNode(hasContentDescription("Show Kind", substring = true)).performClick()
        compose.onNode(hasText(kind) and isSelectable()).assertHeightIsAtLeast(48.dp).performClick()
    }

    private fun field(field: FormField) = compose.onNodeWithTag("field_$field")

    /** Next and Done lead through the form; it stays open until the last one, and then it is one line. */
    @Test
    fun wifi_nextAndDone_leadToTheCode() {
        choose("Wi-Fi")
        // Choosing folds the kinds away: the form is right below.
        compose.onNodeWithText("Kind: Wi-Fi").assertIsDisplayed()
        compose.onNode(isSelectable()).assertDoesNotExist()
        compose.onNodeWithText("Fill in the network to make a QR code.").assertIsDisplayed()

        field(FormField.NETWORK).performTextInput("Cafe Pixel")
        waitForCode("Wi-Fi \u00B7 Cafe Pixel")
        field(FormField.NETWORK).performImeAction()
        field(FormField.PASSWORD).assertIsFocused().performTextInput("lemon-tart")
        field(FormField.NETWORK).assertIsDisplayed()

        field(FormField.PASSWORD).performImeAction()

        compose.onNodeWithTag("link_input_folded").assertIsDisplayed()
        field(FormField.NETWORK).assertDoesNotExist()
        waitForCode("Wi-Fi \u00B7 Cafe Pixel")
        compose.onNodeWithText("Save to Library").performScrollTo().performClick()
        waitFor("Saved to Library")
        stored shouldContainExactly listOf("WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;" to QrLook.CLASSIC)
    }

    @Test
    fun thePassword_showsOnlyOnRequest_andHidesAgain() {
        // What stands in the field, dots or letters; `InputText` beside it is for tests and autofill only.
        fun shown() =
            compose
                .onAllNodes(hasTestTag("field_PASSWORD"))
                .fetchSemanticsNodes()
                .any { "lemon" in it.config[SemanticsProperties.EditableText].text }
        choose("Wi-Fi")
        field(FormField.NETWORK).performTextInput("Cafe Pixel")
        field(FormField.PASSWORD).performTextInput("lemon-tart")
        shown() shouldBe false

        compose.onNodeWithContentDescription("Show Password").performClick()
        shown() shouldBe true
        compose.onNodeWithContentDescription("Hide Password").assertExists()

        field(FormField.PASSWORD).performImeAction()
        shown() shouldBe false
        compose.onNodeWithText("Edit").performClick()
        field(FormField.NETWORK).assertIsFocused()
        shown() shouldBe false
    }

    /** Also when the form stays open because something is missing. */
    @Test
    fun aShownPassword_hidesWhenItsFieldIsLeft() {
        choose("Wi-Fi")
        field(FormField.PASSWORD).performTextInput("lemon-tart")
        compose.onNodeWithContentDescription("Show Password").performClick()

        field(FormField.PASSWORD).performImeAction()

        field(FormField.PASSWORD).assertIsDisplayed()
        compose.onNodeWithContentDescription("Show Password").assertExists()
    }

    /** Before the code is printed, not after. */
    @Test
    fun aNetworkWithoutPassword_saysSo() {
        choose("Wi-Fi")
        field(FormField.NETWORK).performTextInput("Cafe Pixel")
        compose.onNodeWithText("Leave it empty if anyone can join.").assertIsDisplayed()

        field(FormField.PASSWORD).performTextInput("lemon")
        compose.onNodeWithText("Most networks need 8 characters or more.").assertIsDisplayed()
        field(FormField.PASSWORD).performTextClearance()
        field(FormField.PASSWORD).performImeAction()

        compose.onNodeWithText("Wi-Fi, no password \u00B7 Cafe Pixel").assertIsDisplayed()
    }

    @Test
    fun hiddenNetwork_isPartOfTheCode() {
        choose("Wi-Fi")
        field(FormField.NETWORK).performTextInput("Cafe Pixel")

        compose.onNodeWithText("Hidden network").assertIsOff().performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Hidden network") and isOn()).fetchSemanticsNodes().isNotEmpty()
        }
        waitForCode("Wi-Fi \u00B7 Cafe Pixel")
        compose.onNodeWithText("Save to Library").performScrollTo().performClick()
        waitFor("Saved to Library")
        stored.single().first shouldBe "WIFI:S:Cafe Pixel;T:nopass;H:true;;"
    }

    @Test
    fun everyForm_leadsThroughItsFields_andSaysWhatIsMissing() {
        val missing =
            mapOf(
                "Wi-Fi" to "Fill in the network to make a QR code.",
                "Contact" to "Fill in a name or a company to make a QR code.",
                "Email" to "Fill in an email address to make a QR code.",
                "Phone number" to "Fill in a phone number to make a QR code.",
                "Text message" to "Fill in a phone number to make a QR code.",
            )
        CodeKind.entries.drop(1).zip(missing.entries).forEach { (kind, entry) ->
            choose(entry.key)
            compose.onNodeWithText(entry.value).performScrollTo().assertIsDisplayed()
            val fields = FormField.entries.filter { it.kind == kind }
            field(fields.first()).performScrollTo().performClick()
            fields.zipWithNext().forEach { (one, next) ->
                field(one).performImeAction()
                field(next).assertIsFocused()
            }
        }
    }

    /** What was typed as a contact is still there after a look at another kind. */
    @Test
    fun anotherKindAndBack_keepsTheForm() {
        choose("Contact")
        field(FormField.FIRST_NAME).performTextInput("Ana")
        field(FormField.LAST_NAME).performTextInput("Lima")
        waitForCode("Contact \u00B7 Ana Lima")

        choose("Phone number")
        compose.onNodeWithTag("code_square").assertDoesNotExist()
        choose("Contact")

        waitForCode("Contact \u00B7 Ana Lima")
        compose.onNodeWithTag("link_input_folded").assertIsDisplayed()
    }

    @Test
    fun aFullPhone_saysSo() {
        phoneFull = true
        paste("Table 12")
        waitForCode("Table 12")

        compose.onNodeWithText("Save to Library").performScrollTo().performClick()

        waitFor("Couldn't save it. The phone may be full.")
        compose.onNodeWithText("Not saved").assertExists()
    }
}
