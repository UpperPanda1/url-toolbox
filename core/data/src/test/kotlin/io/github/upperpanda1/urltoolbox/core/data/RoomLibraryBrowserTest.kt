package io.github.upperpanda1.urltoolbox.core.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.database.FolderEntity
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemTagEntity
import io.github.upperpanda1.urltoolbox.core.database.TagEntity
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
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
    private val browser = RoomLibraryBrowser(db.items())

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

    private suspend fun tagsOf(id: Long) = db.tags().tagsOf(id).map { it.name }

    @Test
    fun undo_bringsTagsBack() =
        runTest {
            val id = db.items().insert(scan("a").copy(folderId = folder("Work"), title = "Mine", colorLabel = "BLUE"))
            db.tags().link(LibraryItemTagEntity(id, tag("wifi")))
            db.tags().link(LibraryItemTagEntity(id, tag("guests")))
            val before = db.items().get(id)

            browser.delete(setOf(id)).shouldNotBeNull().undo()

            db.items().get(id) shouldBe before
            tagsOf(id) shouldContainExactlyInAnyOrder listOf("wifi", "guests")
        }

    @Test
    fun undo_afterTheFolderWasDeleted_putsItInNoFolder() =
        runTest {
            val work = folder("Work")
            val id = db.items().insert(scan("a").copy(folderId = work))
            val undo = browser.delete(setOf(id)).shouldNotBeNull()
            db.folders().delete(FolderEntity(id = work, name = "Work", createdAt = 0))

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
            db.tags().link(LibraryItemTagEntity(id, gone))
            db.tags().link(LibraryItemTagEntity(id, tag("stays")))
            val undo = browser.delete(setOf(id)).shouldNotBeNull()
            db.tags().delete(TagEntity(id = gone, name = "gone"))

            undo.undo()

            tagsOf(id) shouldBe listOf("stays")
        }

    @Test
    fun undo_afterItWasScannedAndOrganisedAgain_keepsBoth() =
        runTest {
            val id = db.items().insert(scan("a").copy(scanCount = 2))
            db.tags().link(LibraryItemTagEntity(id, tag("before")))
            val undo = browser.delete(setOf(id)).shouldNotBeNull()
            val work = folder("Work")
            val since =
                scan("a", at = 9_000)
                    .copy(folderId = work, title = "Since", colorLabel = "TEAL", note = "n", isFavorite = true)
            db.tags().link(LibraryItemTagEntity(db.items().insert(since), tag("since")))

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
            val undo = browser.delete(setOf(id)).shouldNotBeNull()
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
            ids.forEach { db.tags().link(LibraryItemTagEntity(it, tag)) }

            val undo = browser.delete(ids).shouldNotBeNull()
            db.items().count() shouldBe 0
            undo.undo()

            db.items().count() shouldBe 1_500
            tagsOf(ids.last()) shouldBe listOf("many")
        }

    @Test
    fun delete_someAlreadyGone_undoesTheRest() =
        runTest {
            val id = db.items().insert(scan("a"))

            browser.delete(setOf(id, 99)).shouldNotBeNull().undo()

            db.items().count() shouldBe 1
            browser.delete(setOf(98, 99)) shouldBe null
        }
}
