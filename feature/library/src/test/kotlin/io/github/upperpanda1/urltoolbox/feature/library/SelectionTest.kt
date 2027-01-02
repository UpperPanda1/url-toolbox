package io.github.upperpanda1.urltoolbox.feature.library

import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.core.content.IntentCompat
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/** Several items at once (ui-build-plan.md §9.3). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class SelectionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = Clock.systemUTC().instant()
    private val work = Folder(1, "Work")
    private val home = Folder(2, "Home")
    private val wifi = Tag(1, "wifi")
    private val library =
        FakeLibrary(
            listOf(
                item("one", at = now).copy(folder = work, tags = listOf(wifi)),
                item("two", at = now.minusMillis(1)),
                item("three", at = now.minusMillis(2)).copy(folder = home),
            ),
        )
    private val organise = FakeOrganise(library, listOf(work, home), listOf(wifi, Tag(2, "guests")))

    private val settings = settingsInMemory()

    private fun show() {
        val vm = LibraryParts(library, organise, settings).viewModel()
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                val state by vm.uiState.collectAsState()
                LibraryScreen(state, vm::onEvent, {}, {}, ResultNavigation({ true }, {}, {}, {}))
            }
        }
        waitFor("three")
    }

    private fun waitUntil(check: () -> Unit) = compose.waitUntil(5_000) { runCatching(check).isSuccess }

    private fun waitFor(text: String) = waitUntil { compose.onNodeWithText(text, substring = true).assertExists() }

    private fun gone(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun hold(text: String) = compose.onNodeWithText(text).performTouchInput { longClick() }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun key(text: String) =
        compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("library_selection"))).performClick()

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun of(content: String) = library.stored.value.first { it.content == content }

    @Test
    fun hold_thenTap_selects_andTheListStaysWhereItIs() {
        show()
        val before = compose.onNodeWithText("two").getUnclippedBoundsInRoot()
        hold("two")
        waitFor("1 selected")
        compose.onNodeWithText("two").getUnclippedBoundsInRoot() shouldBe before
        tap("one")
        waitFor("2 selected")
        compose.onNodeWithText("one").assertIsOn()
        compose.onNodeWithText("three").assertIsOff()

        // A tap doesn't open anything meanwhile, and the last one taken off ends it.
        tap("one")
        tap("two")
        waitFor("Library")
        compose.onNodeWithTag("library_selection").assertDoesNotExist()
        compose.onNodeWithTag("code_sheet").assertDoesNotExist()
    }

    @Test
    fun delete_severalAtOnce_andUndo() {
        show()
        hold("one")
        tap("three")
        waitFor("2 selected")
        key("Delete")
        waitFor("2 deleted")
        gone("one")
        gone("three")

        tap("Undo")
        waitFor("one")
        waitFor("three")
        of("one").tags shouldBe listOf(wifi)
    }

    @Test
    fun move_fromDifferentFolders_andUndo_putsEachBack() {
        show()
        hold("one")
        tap("three")
        waitFor("2 selected")
        key("Folder")
        // They are in different ones, so none is chosen.
        compose.onNode(isSelected() and hasAnyAncestor(isDialog())).assertDoesNotExist()
        inDialog("No folder").performClick()
        waitFor("2 taken out of their folder")
        listOf("one", "three").map { of(it).folder } shouldBe listOf(null, null)

        tap("Undo")
        waitUntil { check(of("one").folder == work && of("three").folder == home) }
    }

    @Test
    fun move_toANewFolder_saysWhere() {
        show()
        hold("two")
        tap("one")
        waitFor("2 selected")
        key("Folder")
        tap("New folder")
        compose.onNodeWithText("Name").performTextInput(" Trips ")
        tap("Save")
        waitFor("2 moved to Trips")
        of("two").folder?.name shouldBe "Trips"
        compose.onNodeWithTag("library_selection").assertDoesNotExist()
    }

    @Test
    fun tags_onlySomeHave_showADash_andStayUnlessTapped() {
        show()
        hold("one")
        tap("two")
        waitFor("2 selected")
        key("Tags")
        compose
            .onNode(
                hasText("wifi") and
                    SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
            ).assertExists()
        inDialog("guests").performClick()
        inDialog("Done").performClick()

        waitFor("Tags changed")
        of("one").tags.map { it.name } shouldBe listOf("guests", "wifi")
        of("two").tags.map { it.name } shouldBe listOf("guests")
        tap("Undo")
        waitUntil { check(of("one").tags == listOf(wifi) && of("two").tags.isEmpty()) }
    }

    @Test
    fun tags_doneWithoutAChange_saysNothing() {
        show()
        hold("one")
        waitFor("1 selected")
        key("Tags")
        inDialog("Done").performClick()
        waitFor("Library")
        gone("Tags changed")
    }

    @Test
    fun back_orTheCross_endsOnlyTheSelection() {
        show()
        tap("Folders")
        waitFor("Work")
        tap("Work")
        waitFor("one")
        hold("one")
        waitFor("1 selected")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Rename")
        gone("1 selected")

        hold("one")
        waitFor("1 selected")
        compose.onNodeWithContentDescription("Close").performClick()
        waitFor("Rename")
        compose.onNodeWithText("one").assertIsDisplayed()
    }

    @Test
    fun aSearch_orAnotherWord_endsIt() {
        show()
        // The search finds it, so it isn't only gone from the list.
        hold("two")
        waitFor("1 selected")
        compose.onNodeWithTag("library_search").performTextInput("t")
        waitUntil { gone("1 selected") }
        waitUntil { gone("one") }
        hold("two")
        waitFor("1 selected")
        tap("Folders")
        waitUntil { gone("1 selected") }
    }

    /** Deleted elsewhere, by the clean-up of old scans, say. */
    @Test
    fun whatIsGone_leavesTheSelection() {
        show()
        hold("one")
        tap("two")
        waitFor("2 selected")
        runBlocking { library.delete(setOf(of("two").id)) }
        waitFor("1 selected")
        runBlocking { library.delete(setOf(of("one").id)) }
        waitUntil { compose.onNodeWithTag("library_selection").assertDoesNotExist() }
    }

    @Test
    fun whileSelecting_aRowIsNotSwipedAway() {
        show()
        hold("one")
        waitFor("1 selected")
        compose.onNodeWithText("two").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("two").assertIsDisplayed()
        library.stored.value.size shouldBe 3
    }

    @Test
    fun talkBack_getsSelectAsTheHoldOfARow() {
        show()
        val action = compose.onNodeWithText("two").fetchSemanticsNode().config[SemanticsActions.OnLongClick]
        action.label shouldBe "Select"
        compose.runOnUiThread { action.action?.invoke() }
        waitFor("1 selected")
    }

    /** The row was swiped aside already; it must come back, and nothing may pretend to be undone. */
    @Test
    fun aFullPhone_saysSo_andTheRowComesBack() {
        show()
        library.full = true
        compose.onNodeWithText("two").performTouchInput { swipeLeft() }
        waitFor("Couldn't save it. The phone may be full.")
        waitUntil { compose.onNodeWithText("two").assertIsDisplayed() }
        val at = compose.onNodeWithText("two").getUnclippedBoundsInRoot().left
        waitUntil { compose.onNodeWithText("one").getUnclippedBoundsInRoot().left shouldBe at }

        library.full = false
        hold("one")
        waitFor("1 selected")
        key("Delete")
        waitFor("Deleted")
        library.full = true
        tap("Undo")
        waitFor("Couldn't save it. The phone may be full.")

        // The offer stands: with some room made, they come back after all.
        library.full = false
        tap("Undo")
        waitFor("one")
    }

    /** Out of its last folder, an old scan is ordinary history again (data-model.md §5). */
    @Test
    fun whatNothingKeepsAnyMore_isSaid_onlyWhileOldScansGo() {
        runBlocking { settings.setHistoryRetention(HistoryRetention.DAYS_30) }
        show()
        hold("three")
        waitFor("1 selected")
        key("Folder")
        inDialog("No folder").performClick()
        waitFor("1 taken out of its folder. Scans that nothing else keeps are deleted after 30 days.")

        // "one" is still kept by its tag.
        hold("one")
        waitFor("1 selected")
        key("Folder")
        inDialog("No folder").performClick()
        waitUntil { compose.onNodeWithText("1 taken out of its folder").assertExists() }

        hold("one")
        waitFor("1 selected")
        key("Tags")
        inDialog("wifi").performClick()
        inDialog("Done").performClick()
        waitFor("Tags changed. Scans that nothing else keeps are deleted after 30 days.")
    }

    @Test
    fun anotherTag_orAFolder_keepsThem() {
        runBlocking { settings.setHistoryRetention(HistoryRetention.DAYS_30) }
        show()
        hold("one")
        waitFor("1 selected")
        key("Folder")
        inDialog("Home").performClick()
        waitUntil { compose.onNodeWithText("1 moved to Home").assertExists() }
    }

    @Test
    fun copyList_copiesWhatIsSelected_andTheSelectionStays() {
        show()
        hold("one")
        tap("three")
        waitFor("2 selected")
        key("Copy list")
        waitUntil { clipboard() shouldBe "one\nthree" }
        waitFor("2 selected")
    }

    @Test
    fun shareList_handsItToAndroid() {
        show()
        hold("two")
        tap("three")
        key("Share list")
        val chooser = shadowOf(compose.activity).nextStartedActivity
        val sent = checkNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
        sent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "two\nthree"
    }

    /** Android stops an app that hands over more than a megabyte. */
    @Test
    fun aListThatIsTooLong_isntCopied_andSaysSo() {
        fun big(
            id: Long,
            name: String,
        ) = item(name + "x".repeat(MAX_LIST / 2), at = now.minusMillis(id)).copy(id = id, title = name)
        library.stored.value = listOf(big(1, "big"), big(2, "bigger"), item("three", at = now.minusMillis(3)))
        show()
        hold("big")
        tap("bigger")
        waitFor("2 selected")
        key("Copy list")
        waitFor("That is too much for one list. Choose fewer items.")
        clipboard() shouldBe null

        tap("bigger")
        waitFor("1 selected")
        key("Copy list")
        waitUntil { clipboard()?.length shouldBe MAX_LIST / 2 + "big".length }
    }

    private fun clipboard(): String? =
        compose.activity
            .getSystemService(ClipboardManager::class.java)
            .primaryClip
            ?.getItemAt(0)
            ?.text
            ?.toString()
}
