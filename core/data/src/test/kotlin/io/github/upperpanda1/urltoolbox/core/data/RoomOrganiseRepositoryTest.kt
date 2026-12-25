package io.github.upperpanda1.urltoolbox.core.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class RoomOrganiseRepositoryTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val clock = Clock.fixed(Instant.parse("2026-12-25T08:00:00Z"), ZoneOffset.UTC)
    private val organise = RoomOrganiseRepository(db, clock)

    @After
    fun close() = db.close()

    private suspend fun scan(
        content: String,
        at: Long = 1_000,
    ) = db.items().insert(
        LibraryItemEntity(
            kind = "SCAN",
            content = content,
            contentType = "TEXT",
            source = "CAMERA",
            createdAt = at,
            updatedAt = at,
        ),
    )

    private suspend fun folder(
        name: String,
        parentId: Long? = null,
    ) = organise.createFolder(name, parentId).shouldBeInstanceOf<NameResult.Done>().id

    private suspend fun item(id: Long): SavedItem = organise.item(id).first().shouldNotBeNull()

    private suspend fun tagsOf(id: Long) = item(id).tags.map { it.name }

    private suspend fun allTags() = organise.tags.first().map { "${it.tag.name} ${it.items}" }

    /** From now on some writes fail, as on a full phone; [item] is the one that can't be changed. */
    private suspend fun fillThePhone(item: Long) =
        db.useWriterConnection { connection ->
            listOf(
                "BEFORE UPDATE ON LibraryItem WHEN OLD.id = $item",
                "BEFORE INSERT ON LibraryItemTag WHEN NEW.itemId = $item",
                "BEFORE INSERT ON Folder",
                "BEFORE UPDATE ON Folder",
                "BEFORE DELETE ON Folder",
            ).forEachIndexed { index, write ->
                connection.executeSQL("CREATE TRIGGER full$index $write BEGIN SELECT RAISE(ABORT, 'full'); END")
            }
        }

    @Test
    fun folders_areByName_eachFollowedByItsOwn_withCounts() =
        runTest {
            val work = folder("Work")
            val events = folder("events", work)
            folder("Äpfel")
            folder("Archive", work)
            folder("Bikes")
            organise.move(setOf(scan("a"), scan("b")), work)
            organise.move(setOf(scan("c")), events)
            scan("d")

            organise.folders
                .first()
                .map { "${it.folder.parent?.name}/${it.folder.name} ${it.items} ${it.folders}" }
                .shouldContainExactly(
                    "null/Äpfel 0 0",
                    "null/Bikes 0 0",
                    "null/Work 2 2",
                    "Work/Archive 0 0",
                    "Work/events 1 0",
                )
            organise.unsorted.first() shouldBe 1
        }

    @Test
    fun createFolder_refusesTheSameNameInTheSamePlace_inEveryAlphabet() =
        runTest {
            val work = folder("Über")
            organise.createFolder(" über ") shouldBe NameResult.Taken
            folder("über", work)
            organise.createFolder("ÜBER", work) shouldBe NameResult.Taken
            organise.createFolder(" \n") shouldBe NameResult.Empty
            organise.folders.first().size shouldBe 2
        }

    @Test
    fun createFolder_inAFolderThatIsGone_orIsInOneItself_isRefused() =
        runTest {
            val events = folder("Events", folder("Work"))
            organise.createFolder("Deeper", events) shouldBe NameResult.Gone
            organise.createFolder("Nowhere", 99) shouldBe NameResult.Gone
        }

    @Test
    fun renameFolder_canChangeOnlyTheCapitals_butNotTakeAnothersName() =
        runTest {
            val work = folder("work")
            folder("Home")
            organise.renameFolder(work, "Work") shouldBe NameResult.Done(work)
            organise.renameFolder(work, "home") shouldBe NameResult.Taken
            organise.renameFolder(99, "New") shouldBe NameResult.Gone
            organise.folders.first().map { it.folder.name } shouldContainExactly listOf("Home", "Work")
        }

    @Test
    fun deleteFolder_deletesThoseInIt_andKeepsTheItems() =
        runTest {
            val work = folder("Work")
            val a = scan("a")
            organise.move(setOf(a), folder("Events", work))

            organise.deleteFolder(work) shouldBe true

            organise.folders.first().shouldBeEmpty()
            item(a).folder shouldBe null
        }

    /** What the question before deleting a folder says (ui-build-plan.md §9.4); true for a tag as well. */
    @Test
    fun aScanWhoseFolderOrTagWasDeleted_isOldHistoryAgain() =
        runTest {
            val history = RoomLibraryRepository(db.items(), clock)
            val work = folder("Work")
            organise.move(setOf(scan("old, in a folder")), work)
            organise.changeTags(setOf(scan("old, tagged")), listOf("wifi"), emptySet())
            history.applyRetention(HistoryRetention.DAYS_30) shouldBe 0

            organise.deleteFolder(work)
            history.applyRetention(HistoryRetention.DAYS_30) shouldBe 1
            organise.deleteTag(
                organise.tags
                    .first()
                    .single()
                    .tag.id,
            ) shouldBe true
            history.applyRetention(HistoryRetention.DAYS_30) shouldBe 1
        }

    @Test
    fun setLabel_cleansTheName_andEmptyMeansNone() =
        runTest {
            val id = scan("a")
            organise.setLabel(id, " Office\nWi-Fi ", LabelColor.BLUE) shouldBe true
            item(id).title shouldBe "Office Wi-Fi"
            item(id).labelColor shouldBe LabelColor.BLUE

            organise.setLabel(id, "  ", null) shouldBe true
            item(id).title shouldBe null
            item(id).labelColor shouldBe null
        }

    @Test
    fun aColourThisVersionDoesNotKnow_isNone() =
        runTest {
            val id = scan("a")
            db.items().setLabel(id, "x", "ULTRAVIOLET")
            item(id).labelColor shouldBe null
        }

    @Test
    fun item_hasItsFolderWithTheOneThatIsIn_andItsTags_andIsNullOnceDeleted() =
        runTest {
            val id = scan("a")
            val work = folder("Work")
            val events = folder("Events", work)
            organise.item(id).test {
                awaitItem().shouldNotBeNull().folder shouldBe null
                organise.move(setOf(id), events)
                var latest = awaitItem()
                while (latest?.folder == null) latest = awaitItem()
                latest.folder shouldBe Folder(events, "Events", Folder(work, "Work"))
                cancelAndIgnoreRemainingEvents()
            }
            organise.changeTags(setOf(id), listOf("wifi", "Guests"), emptySet())
            tagsOf(id) shouldContainExactly listOf("Guests", "wifi")
            db.items().delete(id)
            organise.item(id).first() shouldBe null
        }

    @Test
    fun organising_neverMovesAnItemToAnotherDay() =
        runTest {
            val id = scan("a", at = 42)
            organise.setLabel(id, "x", LabelColor.TEAL)
            organise.move(setOf(id), folder("Work")).shouldNotBeNull().undo()
            organise.changeTags(setOf(id), listOf("t"), emptySet()).shouldNotBeNull().undo()
            item(id).updatedAt shouldBe 42
        }

    @Test
    fun move_andUndo_putsEachBackWhereItWas() =
        runTest {
            val work = folder("Work")
            val home = folder("Home")
            val (a, b, c) = listOf(scan("a"), scan("b"), scan("c"))
            organise.move(setOf(a), work)

            val undo = organise.move(setOf(a, b, 99), home).shouldNotBeNull()
            listOf(a, b, c).map { item(it).folder?.name } shouldBe listOf("Home", "Home", null)
            undo.undo()

            listOf(a, b, c).map { item(it).folder?.name } shouldBe listOf("Work", null, null)
        }

    @Test
    fun move_undoneAfterTheOldFolderWasDeleted_leavesItInNone() =
        runTest {
            val work = folder("Work")
            val a = scan("a")
            organise.move(setOf(a), work)
            val undo = organise.move(setOf(a), null).shouldNotBeNull()
            organise.deleteFolder(work)

            undo.undo()

            item(a).folder shouldBe null
        }

    @Test
    fun move_toAFolderThatIsGone_isToNone() =
        runTest {
            val a = scan("a")
            organise.move(setOf(a), folder("Work"))
            organise.move(setOf(a), 99).shouldNotBeNull()
            item(a).folder shouldBe null
        }

    @Test
    fun changeTags_makesNewOnes_findsOldOnesByName_andUndoRestoresEachItem() =
        runTest {
            val (a, b) = listOf(scan("a"), scan("b"))
            organise.changeTags(setOf(a), listOf("wifi", "old"), emptySet())
            val old =
                organise.tags
                    .first()
                    .first { it.tag.name == "old" }
                    .tag.id

            val undo = organise.changeTags(setOf(a, b, 99), listOf("WIFI", "new", " "), setOf(old)).shouldNotBeNull()
            tagsOf(a) shouldContainExactly listOf("new", "wifi")
            tagsOf(b) shouldContainExactly listOf("new", "wifi")
            allTags() shouldContainExactly listOf("new 2", "old 0", "wifi 2")
            undo.undo()

            tagsOf(a) shouldContainExactly listOf("old", "wifi")
            tagsOf(b).shouldBeEmpty()
            allTags() shouldContainExactly listOf("old 1", "wifi 1")
        }

    @Test
    fun changeTags_undoneAfterMoreHappened_touchesOnlyWhatItChanged() =
        runTest {
            val (a, b) = listOf(scan("a"), scan("b"))
            val undo = organise.changeTags(setOf(a, b), listOf("new"), emptySet()).shouldNotBeNull()
            organise.changeTags(setOf(a), listOf("later"), emptySet())
            val c = scan("c")
            organise.changeTags(setOf(c), listOf("new"), emptySet())
            db.items().delete(b)

            undo.undo()

            tagsOf(a) shouldContainExactly listOf("later")
            tagsOf(c) shouldContainExactly listOf("new")
        }

    @Test
    fun renameTag_andDeleteTag() =
        runTest {
            val a = scan("a")
            organise.changeTags(setOf(a), listOf("wifi", "work"), emptySet())
            val (wifi, work) = organise.tags.first().map { it.tag.id }

            organise.renameTag(wifi, "WORK") shouldBe NameResult.Taken
            organise.renameTag(wifi, " Wi-Fi ") shouldBe NameResult.Done(wifi)
            organise.renameTag(99, "x") shouldBe NameResult.Gone
            organise.renameTag(wifi, "") shouldBe NameResult.Empty
            organise.deleteTag(work) shouldBe true

            tagsOf(a) shouldContainExactly listOf("Wi-Fi")
        }

    @Test
    fun aFullPhone_isReported_andNothingIsHalfDone() =
        runTest {
            val (a, b) = listOf(scan("a"), scan("b"))
            val work = folder("Work")
            fillThePhone(item = b)

            organise.move(setOf(a, b), work) shouldBe null
            organise.setLabel(b, "x", null) shouldBe false
            organise.renameFolder(work, "Other") shouldBe NameResult.Failed
            organise.createFolder("New") shouldBe NameResult.Failed
            organise.deleteFolder(work) shouldBe false
            organise.changeTags(setOf(a, b), listOf("new"), emptySet()) shouldBe null

            item(a).folder shouldBe null
            tagsOf(a).shouldBeEmpty()
            allTags().shouldBeEmpty()
            organise.folders.first().map { it.folder.name } shouldContainExactly listOf("Work")
        }
}
