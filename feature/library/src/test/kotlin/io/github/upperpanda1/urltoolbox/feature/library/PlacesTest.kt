package io.github.upperpanda1.urltoolbox.feature.library

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.Place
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/** Folders and tags as places to go into (ui-build-plan.md §9.3), from the taps to the stand-in for the database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class PlacesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = Clock.systemUTC().instant()
    private val work = Folder(1, "Work")
    private val events = Folder(2, "Events", work)
    private val wifi = Tag(1, "wifi")
    private val library =
        FakeLibrary(
            listOf(
                item("loose note", at = now),
                item("work note", at = now).copy(folder = work, tags = listOf(wifi)),
                item("badge", at = now).copy(folder = events),
            ),
        )
    private val organise = FakeOrganise(library, listOf(work, events, Folder(3, "Home")), listOf(wifi))
    private val settings = settingsInMemory()

    private fun show(
        library: FakeLibrary = this.library,
        organise: FakeOrganise = this.organise,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) {
        val vm = LibraryParts(library, organise, settings, savedState = savedState).viewModel()
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                val state by vm.uiState.collectAsState()
                LibraryScreen(state, vm::onEvent, {}, {}, ResultNavigation({ true }, {}, {}, {}))
            }
        }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText(text, substring = true).assertExists() }.isSuccess
        }

    private fun gone(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun tap(text: String) {
        waitFor(text)
        compose.onNodeWithText(text).performClick()
    }

    private fun back() {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    @Test
    fun intoAFolderInAFolder_andBackStepByStep() {
        show()
        tap("Folders")
        waitFor("1 item \u00B7 1 folder")
        gone("badge")
        compose.onNodeWithText("No items").assertIsDisplayed()

        tap("Work")
        waitFor("work note")
        gone("loose note")
        gone("badge")
        tap("Events")
        waitFor("badge")
        compose.onNodeWithText("Work \u203A Events").assertIsDisplayed()
        gone("work note")

        back()
        waitFor("work note")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Home")
        compose.onNodeWithText("Folders").assertIsSelected()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false }
    }

    @Test
    fun whatIsInNoFolder_hasNothingToRename() {
        show()
        tap("Folders")
        tap("Not in a folder")

        waitFor("loose note")
        gone("work note")
        gone("Rename")
        gone("Delete")
    }

    @Test
    fun aNewFolder_atTheTop_andInAFolder_butNotDeeper() {
        show()
        tap("Folders")
        tap("New folder")
        compose.onNode(hasSetTextAction()).performTextInput("Trips")
        tap("Save")
        waitFor("Trips")

        tap("Work")
        waitFor("work note")
        tap("New folder")
        compose.onNode(hasSetTextAction()).performTextInput("Clients")
        tap("Save")
        waitFor("Clients")
        organise.allFolders.value
            .first { it.name == "Clients" }
            .parent shouldBe work

        tap("Events")
        waitFor("badge")
        gone("New folder")
    }

    @Test
    fun rename_whileItIsOpen_showsTheNewName_andRefusesATakenOne() {
        show()
        tap("Folders")
        tap("Work")
        tap("Rename")
        compose.onNode(hasSetTextAction()).performTextReplacement("home")
        waitFor("There is already a folder with that name.")
        gone("Save")
        // Its own name in capitals is fine.
        compose.onNode(hasSetTextAction()).performTextReplacement("WORK")
        gone("There is already a folder with that name.")
        compose.onNode(hasSetTextAction()).performTextReplacement("Office")
        tap("Save")

        waitFor("Office")
        waitFor("work note")
    }

    @Test
    fun deletingAFolder_asks_leadsOut_andKeepsWhatWasInIt() {
        show()
        tap("Folders")
        tap("Work")
        tap("Delete")
        inDialog("The folders in \u201CWork\u201D go, too. What is in them all stays in the Library, without a folder.")
            .assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        organise.allFolders.value.size shouldBe 3

        tap("Delete")
        inDialog("Delete").performClick()

        waitFor("Home")
        gone("Work")
        waitFor("3 items")
        library.stored.value.size shouldBe 3
    }

    /** Without the folder, old scans are ordinary history again (data-model.md §5). */
    @Test
    fun whenScansAreKeptFor30Days_theQuestionSaysWhatElseGoes() {
        runBlocking { settings.setHistoryRetention(HistoryRetention.DAYS_30) }
        show()
        tap("Folders")
        tap("Home")
        waitFor("Nothing in here yet.")
        tap("Delete")
        compose
            .onNodeWithText(
                "You keep scans for 30 days, so older ones that only a folder kept are deleted",
                substring = true,
            ).assertIsDisplayed()
    }

    @Test
    fun whenScansAreKeptForever_nothingElseGoes() {
        show()
        tap("Folders")
        tap("Home")
        tap("Delete")
        inDialog("What is in \u201CHome\u201D stays in the Library, without a folder.").assertIsDisplayed()
        compose.onNodeWithText("You keep scans", substring = true).assertDoesNotExist()
    }

    @Test
    fun aTag_isAPlaceToo() {
        show()
        tap("Tags")
        tap("wifi")
        waitFor("work note")
        gone("loose note")
        gone("New folder")

        tap("Rename")
        compose.onNode(hasSetTextAction()).performTextReplacement("net")
        tap("Save")
        waitFor("net")
        tap("Delete")
        inDialog("What is tagged \u201Cnet\u201D stays in the Library, without the tag.").assertIsDisplayed()
        inDialog("Delete").performClick()
        waitFor("No tags yet")
        library.stored.value.size shouldBe 3
    }

    @Test
    fun noFolders_offersToMakeOne() {
        val library = FakeLibrary(listOf(item("a", at = now)))
        val organise = FakeOrganise(library)
        show(library, organise)
        tap("Folders")
        waitFor("No folders yet")
        gone("Not in a folder")
        tap("New folder")
        compose.onNode(hasSetTextAction()).performTextInput("First")
        tap("Save")
        waitFor("First")
        waitFor("Not in a folder")
    }

    /** Words that lead nowhere would only be in the way of the first scan. */
    @Test
    fun nothingSaved_showsNoWords_unlessThereAreFolders() {
        val empty = FakeLibrary(emptyList())
        show(empty, FakeOrganise(empty))
        waitFor("Nothing saved yet")
        gone("Folders")
    }

    @Test
    fun nothingSaved_butFolders_canStillBeSorted() {
        val empty = FakeLibrary(emptyList())
        show(empty, FakeOrganise(empty, listOf(work)))
        waitFor("Nothing saved yet")
        tap("Folders")
        waitFor("Work")
    }

    @Test
    fun aFullPhone_saysSo() {
        organise.full = true
        show()
        tap("Folders")
        tap("New folder")
        compose.onNode(hasSetTextAction()).performTextInput("x")
        tap("Save")
        waitFor("Couldn't save it. The phone may be full.")
        gone("Undo")
    }

    @Test
    fun afterAndroidEndedTheApp_theFolderIsStillOpen() {
        val saved = SavedStateHandle()
        val first = LibraryParts(library, organise, settings, savedState = saved).viewModel()
        first.onEvent(LibraryEvent.WordChosen(LibraryWord.FOLDERS))
        first.onEvent(LibraryEvent.PlaceOpened(Place.InFolder(2)))

        show(savedState = saved)

        waitFor("Work \u203A Events")
        waitFor("badge")
        gone("loose note")
    }

    /** The folder can be gone by then, or go while it is open: then its word shows what there is. */
    @Test
    fun aFolderThatIsGone_leadsToTheFolders() {
        show()
        tap("Folders")
        tap("Home")
        waitFor("Nothing in here yet.")
        runBlocking { organise.deleteFolder(3) }

        waitFor("Not in a folder")
        gone("Home")
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false }
    }

    /** Back from a folder, the list of folders is where it was. */
    @Test
    fun aLongListOfFolders_isWhereItWas_afterALookIntoOne() {
        val folders = (100L..150L).map { Folder(it, "Folder $it") }
        show(organise = FakeOrganise(library, folders))
        tap("Folders")
        waitFor("Folder 100")
        compose.onNodeWithTag("library_list").performScrollToIndex(45)
        compose.onNodeWithText("Folder 145").performClick()
        waitFor("Nothing in here yet.")
        back()

        waitFor("Folder 145")
        compose.onNodeWithText("Folder 145").assertIsDisplayed()
        gone("Folder 100")
    }

    /** The search field goes with the last item, so "Nothing found" would stay with nothing to clear it. */
    @Test
    fun theLastItemDeletedWhileSearching_leavesAnEmptyLibrary() {
        val one = FakeLibrary(listOf(item("only one", at = now)))
        show(one, FakeOrganise(one, listOf(work)))
        waitFor("only one")
        compose.onNodeWithTag("library_search").performTextInput("onl")
        // Looking at the screen is what lets its clock run on to the end of the pause in typing.
        compose.waitUntil(5_000) {
            compose.onNodeWithText("only one").assertExists()
            one.searches.isNotEmpty()
        }
        compose.waitForIdle()
        runBlocking {
            one.delete(
                setOf(
                    one.stored.value
                        .single()
                        .id,
                ),
            )
        }

        waitFor("Nothing saved yet")
        compose.waitForIdle()
        gone("Nothing found")
    }

    @Test
    fun aHugePaste_isCutToWhatASearchCanBe() {
        show()
        waitFor("loose note")
        compose.onNodeWithTag("library_search").performTextInput("x".repeat(100_000))
        waitFor("Nothing found")
        library.searches.last().length shouldBe 200
    }
}
