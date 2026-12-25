package io.github.upperpanda1.urltoolbox.core.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.database.FolderEntity
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.database.TagEntity
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class RoomLibraryBrowserTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val browser = RoomLibraryBrowser(db)

    @After
    fun close() = db.close()

    private fun scan(
        content: String,
        at: Long = 1_000,
    ) = LibraryItemEntity(
        kind = "SCAN",
        content = content,
        contentType = "TEXT",
        source = "CAMERA",
        createdAt = at,
        updatedAt = at,
    )

    private suspend fun folder(name: String) = db.folders().insert(FolderEntity(name = name, createdAt = 0))

    private suspend fun tag(name: String) = db.tags().insert(TagEntity(name = name))

    private suspend fun tagsOf(id: Long) =
        db
            .items()
            .watch(id)
            .first()
            ?.tags
            .orEmpty()
            .map { it.name }

    @Test
    fun undo_bringsTagsBack() =
        runTest {
            val id = db.items().insert(scan("a").copy(folderId = folder("Work"), title = "Mine", colorLabel = "BLUE"))
            db.items().link(id, tag("wifi"))
            db.items().link(id, tag("guests"))
            val before = db.items().get(id)

            browser
                .delete(setOf(id))
                .shouldBeInstanceOf<DeleteResult.Done>()
                .undo
                .undo()

            db.items().get(id) shouldBe before
            tagsOf(id) shouldContainExactlyInAnyOrder listOf("wifi", "guests")
        }

    @Test
    fun undo_afterTheFolderWasDeleted_putsItInNoFolder() =
        runTest {
            val work = folder("Work")
            val id = db.items().insert(scan("a").copy(folderId = work))
            val undo = browser.delete(setOf(id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            db.folders().delete(work)

            undo.undo()

            db
                .items()
                .get(id)
                .shouldNotBeNull()
                .folderId shouldBe null
        }

    @Test
    fun undo_afterATagWasDeleted_bringsTheOthers() =
        runTest {
            val gone = tag("gone")
            val id = db.items().insert(scan("a"))
            db.items().link(id, gone)
            db.items().link(id, tag("stays"))
            val undo = browser.delete(setOf(id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            db.tags().delete(gone)

            undo.undo()

            tagsOf(id) shouldBe listOf("stays")
        }

    @Test
    fun undo_afterItWasScannedAndOrganisedAgain_keepsBoth() =
        runTest {
            val id = db.items().insert(scan("a").copy(scanCount = 2))
            db.items().link(id, tag("before"))
            val undo = browser.delete(setOf(id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            val work = folder("Work")
            val since =
                scan("a", at = 9_000)
                    .copy(folderId = work, title = "Since", colorLabel = "TEAL", note = "n", isFavorite = true)
            db.items().link(db.items().insert(since), tag("since"))

            undo.undo()

            db.items().count() shouldBe 1
            val merged = db.items().get(id).shouldNotBeNull()
            merged.title shouldBe "Since"
            merged.colorLabel shouldBe "TEAL"
            merged.folderId shouldBe work
            merged.note shouldBe "n"
            merged.isFavorite shouldBe true
            merged.scanCount shouldBe 3
            merged.createdAt shouldBe 1_000
            merged.updatedAt shouldBe 9_000
            tagsOf(id) shouldContainExactlyInAnyOrder listOf("before", "since")
        }

    @Test
    fun undo_whenBothWereOrganised_whatWasPutBackWins() =
        runTest {
            val home = folder("Home")
            val id = db.items().insert(scan("a").copy(folderId = home, title = "Before", colorLabel = "PINK"))
            val undo = browser.delete(setOf(id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            db.items().insert(scan("a").copy(folderId = folder("Work"), title = "Since", colorLabel = "TEAL"))

            undo.undo()

            val merged = db.items().get(id).shouldNotBeNull()
            merged.title shouldBe "Before"
            merged.colorLabel shouldBe "PINK"
            merged.folderId shouldBe home
        }

    @Test
    fun delete_1500Items_andUndo() =
        runTest {
            val tag = tag("many")
            val ids = (1L..1_500L).map { db.items().insert(scan("c$it", at = it)) }.toSet()
            ids.forEach { db.items().link(it, tag) }

            val undo = browser.delete(ids).shouldBeInstanceOf<DeleteResult.Done>().undo
            db.items().count() shouldBe 0
            undo.undo()

            db.items().count() shouldBe 1_500
            tagsOf(ids.last()) shouldBe listOf("many")
        }

    @Test
    fun delete_someAlreadyGone_undoesTheRest() =
        runTest {
            val id = db.items().insert(scan("a"))

            browser
                .delete(setOf(id, 99))
                .shouldBeInstanceOf<DeleteResult.Done>()
                .undo
                .undo()

            db.items().count() shouldBe 1
            browser.delete(setOf(98, 99)) shouldBe DeleteResult.NothingThere
        }

    private suspend fun execute(sql: String) = db.useWriterConnection { it.executeSQL(sql) }

    private suspend fun failOn(write: String) =
        execute("CREATE TRIGGER full BEFORE $write BEGIN SELECT RAISE(ABORT, 'full'); END")

    /** Neither stops the app, and an item is never half gone. */
    @Test
    fun aFullPhone_keepsEverything_andUndoCanBeTriedAgain() =
        runTest {
            val ids = listOf("a", "b").map { db.items().insert(scan(it)) }.toSet()
            failOn("DELETE ON LibraryItem WHEN OLD.id = ${ids.last()}")
            browser.delete(ids) shouldBe DeleteResult.Failed
            db.items().count() shouldBe 2
            execute("DROP TRIGGER full")

            val undo = browser.delete(ids).shouldBeInstanceOf<DeleteResult.Done>().undo
            failOn("INSERT ON LibraryItem WHEN NEW.content = 'b'")
            undo.undo() shouldBe false
            db.items().count() shouldBe 0
            execute("DROP TRIGGER full")

            undo.undo() shouldBe true
            db.items().count() shouldBe 2
        }

    @Test
    fun items_ofEachPlace_withFolderAndTags() =
        runTest {
            val work = folder("Work")
            val events = db.folders().insert(FolderEntity(name = "Events", parentId = work, createdAt = 0))
            val wifi = tag("wifi")
            db.items().insert(scan("loose", at = 1))
            db.items().insert(scan("in work", at = 2).copy(folderId = work))
            val inEvents = db.items().insert(scan("in events", at = 3).copy(folderId = events, colorLabel = "PINK"))
            db.items().link(inEvents, wifi)

            suspend fun of(place: Place) = browser.items(place, limit = 9).first().map { it.content }
            of(Place.All) shouldBe listOf("in events", "in work", "loose")
            of(Place.InFolder(work)) shouldBe listOf("in work")
            of(Place.Unsorted) shouldBe listOf("loose")
            of(Place.WithTag(wifi)) shouldBe listOf("in events")
            val item = browser.items(Place.WithTag(wifi), limit = 1).first().single()
            item.folder shouldBe Folder(events, "Events", Folder(work, "Work"))
            item.tags shouldBe listOf(Tag(wifi, "wifi"))
            item.labelColor shouldBe LabelColor.PINK
        }

    @Test
    fun items_andSearch_canBeOfOneKind_andKindsSaysWhichThereAre() =
        runTest {
            browser.kinds.first() shouldBe emptySet()
            db.items().insert(scan("lemon a", at = 1))
            db.items().insert(scan("lemon b", at = 2).copy(kind = "SHORT_LINK"))
            db.items().insert(scan("lemon c", at = 3).copy(kind = "FROM_2030"))

            browser.items(Place.All, ItemKind.SHORT_LINK, 9).first().map { it.content } shouldBe listOf("lemon b")
            browser.search("lemon", ItemKind.SHORT_LINK, 9).first().map { it.content } shouldBe listOf("lemon b")
            browser.search("lemon", limit = 9).first().size shouldBe 3
            browser.kinds.first() shouldBe setOf(ItemKind.SCAN, ItemKind.SHORT_LINK)
        }

    @Test
    fun items_1000_inStepsOf100_noneTwiceOrMissing() =
        runTest {
            // Many at the same moment, so that only the id orders them.
            repeat(1_000) { db.items().insert(scan("c$it", at = it / 50L)) }
            var before = emptyList<Long>()
            for (limit in 100..1_100 step 100) {
                val ids = browser.items(Place.All, limit = limit).first().map { it.id }
                ids.size shouldBe minOf(limit, 1_000)
                ids.take(before.size) shouldBe before
                before = ids
            }
            before.toSet().size shouldBe 1_000
        }

    /** SQLite's own comparison knows the capitals of ASCII only. */
    @Test
    fun search_findsTagsAndFoldersByName_inEveryAlphabet() =
        runTest {
            val tagged = db.items().insert(scan("tagged"))
            listOf("Работа", "Étude", "100%", "🎉 party").forEach { db.items().link(tagged, tag(it)) }
            db.items().insert(scan("in a folder").copy(folderId = folder("Über uns")))
            db.items().link(db.items().insert(scan("other")), tag("100 things"))

            suspend fun found(typed: String) = browser.search(typed, limit = 9).first().map { it.content }
            for (typed in listOf("работ", "ÉTU", "etude", "e\u0301tude", "100%", "🎉")) {
                found(typed) shouldBe listOf("tagged")
            }
            for (typed in listOf("über", "UBER U", " über ")) found(typed) shouldBe listOf("in a folder")
            for (typed in listOf("uns", "%", "_", "\u0301")) found(typed) shouldBe emptyList()
        }

    @Test
    fun search_seesATagThatIsRenamedMeanwhile() =
        runTest {
            val a = db.items().insert(scan("a"))
            val id = tag("old")
            db.items().link(a, id)
            browser.search("new", limit = 9).test {
                awaitItem() shouldBe emptyList()
                db.tags().rename(id, "New")
                var found = awaitItem()
                while (found.isEmpty()) found = awaitItem()
                found.single().id shouldBe a
                cancelAndIgnoreRemainingEvents()
            }
        }
}
