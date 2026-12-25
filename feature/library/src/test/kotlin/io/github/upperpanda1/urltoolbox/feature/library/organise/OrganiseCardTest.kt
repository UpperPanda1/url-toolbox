package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.feature.library.FakeLibrary
import io.github.upperpanda1.urltoolbox.feature.library.FakeOrganise
import io.github.upperpanda1.urltoolbox.feature.library.item
import io.github.upperpanda1.urltoolbox.feature.library.settingsInMemory
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class OrganiseCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val work = Folder(1, "Work")
    private val a = item("a")
    private val library = FakeLibrary(listOf(a, item("b").copy(title = "The other")))
    private val organise =
        FakeOrganise(library, listOf(work, Folder(2, "Events", work)), listOf(Tag(1, "guests"), Tag(2, "wifi")))
    private var shown by mutableStateOf(a.id)

    private fun show(repository: OrganiseRepository = organise) {
        val vm = OrganiseViewModel(repository, settingsInMemory())
        compose.setContent { UrlToolboxTheme(dynamicColor = false) { OrganiseCard(shown, vm) } }
        waitFor { compose.onNodeWithText("Organise").assertExists() }
    }

    private fun open(row: String) {
        if (runCatching { compose.onNodeWithContentDescription("Hide Organise").assertExists() }.isFailure) {
            compose.onNodeWithContentDescription("Show Organise").performClick()
        }
        compose.onNodeWithText(row).performClick()
    }

    private fun waitFor(check: () -> Unit) = compose.waitUntil(5_000) { runCatching(check).isSuccess }

    private fun stored() = library.stored.value.first { it.id == a.id }

    @Test
    fun label_nameAndColour_showInOneLine_onceTheCardIsFolded() {
        show()
        open("Label")
        compose.onNodeWithText("No colour").assertIsSelected()
        compose.onNodeWithText("Name").performTextInput("Office Wi-Fi")
        compose.onNodeWithText("Blue").performScrollTo().performClick()
        compose.onNodeWithText("Done").performClick()

        waitFor { compose.onNodeWithText("Office Wi-Fi").assertIsDisplayed() }
        stored().labelColor shouldBe LabelColor.BLUE
        compose.onNodeWithContentDescription("Hide Organise").performClick()
        compose.onNodeWithText("Office Wi-Fi").assertIsDisplayed()
    }

    @Test
    fun aColourAlone_isCalledByItsName_andCanBeTakenOff() {
        show()
        open("Label")
        compose.onNodeWithText("Teal").performScrollTo().performClick()
        compose.onNodeWithText("Done").performClick()
        waitFor { compose.onNodeWithText("Teal").assertIsDisplayed() }

        open("Label")
        compose.onNodeWithText("No colour").performClick()
        compose.onNodeWithText("Done").performClick()
        waitFor { check(stored().labelColor == null) }
    }

    @Test
    fun cancel_changesNothing_inAnyDialog() {
        show()
        val before = stored()
        open("Label")
        compose.onNodeWithText("Name").performTextInput("x")
        compose.onNodeWithText("Cancel").performClick()
        open("Tags")
        compose.onNodeWithText("wifi").performClick()
        compose.onNodeWithText("Cancel").performClick()
        open("Folder")
        compose.onNodeWithText("New folder").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        stored() shouldBe before
        organise.allFolders.value.size shouldBe 2
        // Opened again, a dialog starts from what is, not from what was dropped.
        open("Tags")
        compose.onNodeWithText("wifi").assertIsOff()
    }

    @Test
    fun aTapOnAFolder_movesItThere_andTheDialogSaysSoNextTime() {
        show()
        open("Folder")
        compose.onNodeWithText("No folder").assertIsSelected()
        compose.onNodeWithText("Work \u203A Events").performClick()

        waitFor { compose.onNodeWithText("Work \u203A Events").assertIsDisplayed() }
        compose.onNodeWithText("Cancel").assertDoesNotExist()
        open("Folder")
        compose
            .onNode(
                androidx.compose.ui.test
                    .isSelected(),
            ).assertIsDisplayed()
        compose.onNodeWithText("No folder").performClick()
        waitFor { check(stored().folder == null) }
    }

    @Test
    fun aNewFolder_getsTheItem_butNotATakenName() {
        show()
        open("Folder")
        compose.onNodeWithText("New folder").performClick()
        compose.onNodeWithText("Save").assertDoesNotExist()
        compose.onNodeWithText("Name").performTextInput(" WORK ")
        compose.onNodeWithText("There is already a folder with that name.").assertIsDisplayed()
        compose.onNodeWithText("Save").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.onNodeWithText("Cancel").assertIsDisplayed()

        // Free at the top, although a folder inside Work has it.
        compose.onNode(hasSetTextAction()).performTextReplacement("Events")
        compose.onNodeWithText("Save").performClick()

        waitFor { check(stored().folder?.name == "Events" && stored().folder?.parent == null) }
    }

    @Test
    fun tags_tickTypeAndDoneAtOnce() {
        show()
        open("Tags")
        compose.onNodeWithText("wifi").performClick()
        compose.onNodeWithText("wifi").assertIsOn()
        compose.onNodeWithText("Add a tag").performTextInput("new")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.onNodeWithText("new").assertIsOn()
        compose.onNode(hasSetTextAction()).performTextInput("late")
        compose.onNodeWithText("Done").performClick()

        waitFor { check(stored().tags.map { it.name } == listOf("late", "new", "wifi")) }
        waitFor { compose.onNodeWithText("late, new, wifi").assertIsDisplayed() }
    }

    @Test
    fun aFullPhone_isSaidInTheCard() {
        organise.full = true
        show()
        open("Folder")
        compose.onNodeWithText("Work").performClick()
        waitFor { compose.onNodeWithText("Couldn't save it. The phone may be full.").assertIsDisplayed() }
    }

    @Test
    fun fiftyFolders_canAllBeReached_andTheButtonsStay() {
        organise.allFolders.value = (10L..59L).map { Folder(it, "Folder $it") }
        show()
        open("Folder")

        compose.onNodeWithText("New folder").assertIsDisplayed()
        compose.onNodeWithText("Folder 59").performScrollTo().performClick()

        waitFor { check(stored().folder?.id == 59L) }
    }

    /** The next item is never read here, so the wrong name would stay. */
    @Test
    fun anotherItem_neverShowsTheValuesOfTheOneBefore() {
        library.change({ it.id == a.id }) { it.copy(title = "Mine") }
        val slow =
            object : OrganiseRepository by organise {
                override fun item(id: Long) = if (id == a.id) organise.item(id) else flow { awaitCancellation() }
            }
        show(slow)
        compose.onNodeWithText("Mine").assertIsDisplayed()

        shown =
            library.stored.value
                .last()
                .id
        compose.waitForIdle()

        compose.onNodeWithText("Mine").assertDoesNotExist()
    }
}
