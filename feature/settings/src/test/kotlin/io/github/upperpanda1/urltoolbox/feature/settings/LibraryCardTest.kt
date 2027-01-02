package io.github.upperpanda1.urltoolbox.feature.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.transfer.Export
import io.github.upperpanda1.urltoolbox.core.data.transfer.FileReading
import io.github.upperpanda1.urltoolbox.core.data.transfer.ImportSummary
import io.github.upperpanda1.urltoolbox.core.data.transfer.Imported
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryContents
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryTransfer
import io.github.upperpanda1.urltoolbox.core.data.transfer.MAX_FILE_BYTES
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.ui.file.ChosenPlace
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.RandomAccessFile
import java.time.Instant
import java.time.LocalDate

/** Every state of ui-build-plan.md §12.4, with the real view model and real files; only the library is made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class LibraryCardTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val library =
        object : LibraryTransfer {
            override val size = MutableStateFlow(42)
            var asked = 0
            var contents: suspend () -> LibraryContents? = { LibraryContents(42, 2) }
            var export: suspend () -> Export? = { Export("the library".toByteArray(), 42) }
            var read: suspend (String) -> FileReading = { FileReading.NotOurs }

            override suspend fun contents() = contents.also { asked++ }()

            override suspend fun export() = export.invoke()

            override suspend fun read(bytes: ByteArray) = read(bytes.decodeToString())
        }

    /** Stands for Android's windows: [opened] says what it was asked, [answer] is what the reader chose. */
    private val windows =
        object : ActivityResultRegistry() {
            var opened: Any? = null
            var isThere = true
            private var request = 0

            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                if (!isThere) throw ActivityNotFoundException()
                opened = if (input is Array<*>) input.toList() else input
                request = requestCode
            }

            fun answer(place: Uri?) {
                compose.runOnUiThread { dispatchResult(request, place) }
                compose.waitForIdle()
            }
        }

    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)

    private fun model() =
        TransferViewModel(library, ChosenPlace(ApplicationProvider.getApplicationContext()))
            .also { models.put("transfer", it) }

    /** Another one after a restoration is what remains when Android ended the app. */
    private var current: TransferViewModel? = null

    private fun show() {
        current = model()
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = windows
            }
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                UrlToolboxTheme(dynamicColor = false) {
                    val vm = remember { checkNotNull(current) }
                    val state by vm.uiState.collectAsState()
                    val snackbar = remember { SnackbarHostState() }
                    SettingsPage("Settings", "settings", {}, snackbar = snackbar) {
                        LibraryCard(state, vm::onEvent, rememberFileWindows(vm::onEvent), snackbar)
                    }
                }
            }
        }
        waitFor("Import")
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText(text).assertExists() }.isSuccess }

    private fun shows(vararg texts: String) = texts.forEach { compose.onNodeWithText(it).assertIsDisplayed() }

    private fun isGone(vararg texts: String) = texts.forEach { compose.onNodeWithText(it).assertDoesNotExist() }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    /** The title of the question and its button can have the same word as the key behind it. */
    private fun confirm(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

    private fun file(text: String = ""): File = folder.newFile().apply { writeText(text) }

    private fun choose(file: File) {
        tap("Import")
        windows.answer(Uri.fromFile(file))
    }

    private fun ready(
        about: ImportSummary,
        import: suspend () -> Imported? = { Imported(about.added + about.completed) },
    ) = FileReading.Ready(about, import)

    private val some = ImportSummary(Instant.parse("2026-12-27T10:00:00Z"), total = 38, added = 35, completed = 3)

    @Test
    fun ready_offersBoth_andWithoutItems_onlyTheImport() {
        show()
        shows("It is only on this phone. Keep a copy in a file, or take it to another phone.", "Export", "Import")

        library.size.value = 0
        waitFor("Nothing to export yet. A file from another phone can be imported.")
        isGone("Export")
    }

    @Test
    fun export_saysWhatGoesIn_asksForAPlace_andSaysWhenItIsThere() {
        val place = file("an older and longer export")
        show()

        tap("Export")
        waitFor("Export your library?")
        shows(
            "42 items go into the file in plain text, 2 Wi-Fi passwords among them. " +
                "Anyone who has the file can read it.",
            "Your keys for services aren't in it.",
        )
        windows.opened shouldBe null
        confirm("Choose a place")
        windows.opened shouldBe "url-toolbox-${LocalDate.now()}.json"
        isGone("Export your library?")

        windows.answer(Uri.fromFile(place))
        waitFor("Exported 42 items.")
        place.readText() shouldBe "the library"
    }

    @Test
    fun export_withoutPasswords_doesNotSpeakOfThem() {
        library.contents = { LibraryContents(1, 0) }
        show()
        tap("Export")
        waitFor("1 item goes into the file in plain text. Anyone who has the file can read it.")
        confirm("Cancel")
        isGone("Export your library?")
        windows.opened shouldBe null
    }

    @Test
    fun export_tappedTwice_asksOnce() {
        val counted = CompletableDeferred<LibraryContents>()
        library.contents = { counted.await() }
        show()
        tap("Export")
        tap("Export")
        counted.complete(LibraryContents(42, 0))
        waitFor("Export your library?")
        library.asked shouldBe 1
    }

    @Test
    fun export_thatCantBeWritten_saysSo_untilTheNextTap() {
        show()
        tap("Export")
        waitFor("Export your library?")
        confirm("Choose a place")
        windows.answer(Uri.fromFile(File("/nowhere/at/all.json")))
        waitFor("The file couldn't be written")
        shows("Try another place. If you replaced a file, that one may be damaged now.", "Export", "Import")

        tap("Import")
        isGone("The file couldn't be written")
    }

    @Test
    fun export_ofALibraryThatCantBeRead_leavesNoEmptyFile() {
        val place = file("")
        library.export = { null }
        show()
        tap("Export")
        waitFor("Export your library?")
        confirm("Choose a place")
        windows.answer(Uri.fromFile(place))
        waitFor("Your library couldn't be exported")
        shows("It is too big for one file, or it can't be read.")

        library.contents = { null }
        tap("Export")
        waitFor("Your library couldn't be exported")
        isGone("Export your library?")
    }

    @Test
    fun androidsWindow_closedWithoutAChoice_isAnAnswer() {
        show()
        tap("Import")
        windows.opened shouldBe listOf("*/*")
        windows.answer(null)
        shows("Export", "Import")
    }

    /** Android may need the memory while its own window is in front. The choice then arrives in a new app. */
    @Test
    fun androidsWindow_answersAlso_whenTheAppWasEndedMeanwhile() {
        val place = file()
        show()
        tap("Export")
        waitFor("Export your library?")
        confirm("Choose a place")
        current = model()
        restoration.emulateSavedInstanceStateRestore()
        windows.answer(Uri.fromFile(place))
        waitFor("Exported 42 items.")
        place.readText() shouldBe "the library"
    }

    @Test
    fun withoutAnAppForFiles_itSaysSo() {
        windows.isThere = false
        show()
        tap("Import")
        waitFor("No app can do that.")
    }

    @Test
    fun import_saysWhatWouldComeIn_andDoesItOnlyThen() {
        var imported = 0
        library.read = { text ->
            check(text == "a file")
            ready(
                some.copy(names = 4, expired = 12, keptDays = 30, unreadable = 2),
            ) { Imported(38).also { imported++ } }
        }
        show()
        choose(file("a file"))
        waitFor("Import these items?")
        shows(
            "38 items, exported on December 27, 2026.",
            "35 are new. 3 items you already have get a name, colour, folder or tags from it. " +
                "4 folders and tags come along.",
            "12 old scans are left out, because you keep scans for 30 days.",
            "2 can't be read and are left out.",
            "Only import files you made yourself.",
        )
        // The phone was turned: the question is still there.
        restoration.emulateSavedInstanceStateRestore()
        shows("Import these items?")
        imported shouldBe 0

        confirm("Import")
        waitFor("38 items imported.")
        imported shouldBe 1
        isGone("Import these items?")
    }

    @Test
    fun import_dropped_changesNothing() {
        library.read = { ready(ImportSummary(null, total = 1, added = 1)) { error("nobody said yes") } }
        show()
        choose(file())
        waitFor("Import these items?")
        shows("1 item is in the file.", "1 is new.", "Only import files you made yourself.")
        isGone("0 are new.")
        confirm("Cancel")
        shows("Export", "Import")
    }

    @Test
    fun import_onAFullPhone_saysSo() {
        library.read = { ready(some) { null } }
        show()
        choose(file())
        waitFor("Import these items?")
        confirm("Import")
        waitFor("The items couldn't be saved")
        shows("The phone may be full. Nothing was imported.")
    }

    @Test
    fun foldersAndTagsAlone_areAsked_andSaid() {
        library.read = { ready(ImportSummary(null, total = 38, added = 0, names = 2)) }
        show()
        choose(file())
        waitFor("Import these items?")
        shows("38 items are in the file.", "2 folders and tags come along.")
        confirm("Import")
        waitFor("2 folders and tags imported.")
    }

    @Test
    fun aFileWithNothingNew_isNoQuestion() {
        library.read = { ready(ImportSummary(null, total = 38, added = 0)) }
        show()
        choose(file())
        waitFor("Everything in this file is in your library already.")
        isGone("Import these items?")
    }

    @Test
    fun aFileWithOnlyWhatIsLeftOut_saysWhy() {
        library.read =
            { ready(ImportSummary(null, total = 2, added = 0, expired = 1, keptDays = 90, unreadable = 1)) }
        show()
        choose(file())
        waitFor("Nothing to import")
        shows(
            "1 old scan is left out, because you keep scans for 90 days. 1 can't be read and is left out.",
        )
    }

    @Test
    fun whatIsNoExport_isSaidAsWhatItIs() {
        show()
        for (
        (reading, title, text) in listOf(
            Triple(FileReading.NotOurs, "This isn't an export from URL Toolbox", "Nothing was imported."),
            Triple(FileReading.Damaged, "This file is damaged", "Nothing was imported. Try another copy."),
            Triple(FileReading.Newer, "This file is from a newer URL Toolbox", "Update the app, then import it."),
            Triple(FileReading.TooBig, "This file is too big", "Nothing was imported."),
            Triple(
                FileReading.LibraryUnreadable,
                "Your library couldn't be read",
                "Nothing was imported.",
            ),
        )
        ) {
            library.read = { reading }
            choose(file())
            waitFor(title)
            shows(text, "Export", "Import")
        }
        choose(File("/nowhere/at/all.json"))
        waitFor("This file couldn't be opened")
        shows("Try another copy.")
    }

    /** A film, say: it isn't even read to its end. */
    @Test
    fun aHugeFile_isNotRead() {
        library.read = { error("too big to be read") }
        val huge = file().also { file -> RandomAccessFile(file, "rw").use { it.setLength(MAX_FILE_BYTES + 1L) } }
        show()
        choose(huge)
        waitFor("This file is too big")
    }

    @Test
    fun whatIsGoingOn_canBeCancelled() {
        var stopped = 0
        val forever: suspend () -> Nothing = {
            try {
                awaitCancellation()
            } finally {
                stopped++
            }
        }
        library.export = { forever() }
        library.read = { if (it == "fine") ready(some) { forever() } else forever() }
        show()

        tap("Export")
        waitFor("Export your library?")
        confirm("Choose a place")
        windows.answer(Uri.fromFile(file()))
        waitFor("Exporting…")
        isGone("Export", "Import")
        tap("Cancel")
        shows("Export", "Import")

        choose(file())
        waitFor("Reading the file…")
        tap("Cancel")

        choose(file("fine"))
        waitFor("Import these items?")
        confirm("Import")
        waitFor("Importing…")
        tap("Cancel")
        shows("Export", "Import")
        compose.waitUntil(5_000) { stopped == 3 }
    }

    /** The first one may be stuck in a slow place, and tidies up there when it comes free. */
    @Test
    fun afterCancel_theNextOneWaitsForTheLast() {
        val order = mutableListOf<String>()
        val slow = CompletableDeferred<Unit>()
        library.read = {
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) { slow.await() }
                order += "tidied up"
            }
        }
        show()
        choose(file())
        waitFor("Reading the file…")
        tap("Cancel")
        library.read = { FileReading.NotOurs.also { order += "next" } }
        choose(file())
        waitFor("Reading the file…")
        order shouldBe emptyList()
        slow.complete(Unit)
        waitFor("This isn't an export from URL Toolbox")
        order shouldBe listOf("tidied up", "next")
    }

    /** Also behind one that was cancelled while it waited, and the reader sees that something is going on. */
    @Test
    fun afterTwoCancels_theThirdWaitsForBoth_andSaysSo() {
        val order = mutableListOf<String>()
        val slow = CompletableDeferred<Unit>()
        library.read = {
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) { slow.await() }
                order += "tidied up"
            }
        }
        library.contents = { LibraryContents(1, 0).also { order += "asked" } }
        show()
        choose(file())
        waitFor("Reading the file…")
        tap("Cancel")
        choose(file())
        waitFor("Reading the file…")
        tap("Cancel")
        tap("Export")
        waitFor("Exporting…")
        shows("Cancel")
        order shouldBe emptyList()
        slow.complete(Unit)
        waitFor("Export your library?")
        order.first() shouldBe "tidied up"
        order.last() shouldBe "asked"
    }

    /** Back during an import: it ends with the screen, and the library's own rule makes that all or nothing. */
    @Test
    fun leavingTheScreen_endsWhatIsGoingOn() {
        var isStopped = false
        library.read = {
            try {
                awaitCancellation()
            } finally {
                isStopped = true
            }
        }
        show()
        choose(file())
        waitFor("Reading the file…")
        compose.runOnUiThread { models.clear() }
        compose.waitUntil(5_000) { isStopped }
    }

    @Test
    fun export_namesLoginKeysBesideThePasswords() {
        library.contents = { LibraryContents(items = 42, passwords = 2, loginKeys = 1) }
        show()
        tap("Export")
        waitFor("Export your library?")
        shows(
            "42 items go into the file in plain text, 2 Wi-Fi passwords and 1 login key or eSIM among them. " +
                "Anyone who has the file can read it.",
        )
    }

    @Test
    fun export_namesLoginKeysAlone() {
        library.contents = { LibraryContents(items = 1, passwords = 0, loginKeys = 2) }
        show()
        tap("Export")
        waitFor("Export your library?")
        shows(
            "1 item goes into the file in plain text, with 2 login keys or eSIMs. " +
                "Anyone who has the file can read it.",
        )
    }
}
