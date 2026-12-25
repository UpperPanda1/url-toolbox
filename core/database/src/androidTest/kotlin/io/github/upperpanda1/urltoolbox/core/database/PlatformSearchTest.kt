package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The library on the phone's own SQLite: Robolectric ships its own build, so this checks that the platform one (back to
 * API 26) creates the FTS4 `unicode61` table, folds case and accents, and understands the queries the same way.
 */
@RunWith(AndroidJUnit4::class)
class PlatformSearchTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().targetContext,
                LibraryDatabase::class.java,
            ).setDriver(AndroidSQLiteDriver())
            .build()
    private val items = db.items()

    @After
    fun close() = db.close()

    private fun scan(content: String) =
        LibraryItemEntity(
            kind = "SCAN",
            content = content,
            contentType = "TEXT",
            source = "CAMERA",
            createdAt = 1,
            updatedAt = 1,
        )

    private suspend fun found(
        typed: String,
        tagIds: List<Long> = emptyList(),
        folderIds: List<Long> = emptyList(),
    ) = items
        .search(FtsQuery.of(typed) ?: FtsQuery.NOTHING, tagIds, folderIds, limit = 10)
        .first()
        .map { it.item.content }

    @Test
    fun schemaCreates_andSearchFoldsCaseAndAccents() =
        runBlocking<Unit> {
            items.insert(scan("https://example.com/Grüße").copy(title = "Café"))
            for (typed in listOf("gru", "GRÜ", "cafe", "cafe\u0301", "EXAMPLE")) {
                assertEquals(typed, listOf("https://example.com/Grüße"), found(typed))
            }
            assertEquals(emptyList<String>(), found("ample"))
        }

    @Test
    fun piecesOfAWord_areFoundOnlyTogether() =
        runBlocking<Unit> {
            listOf("বাংলা ভাষা", "বল লাল", "http://192.168.1.1/", "10.1.192.5 168").forEach { items.insert(scan(it)) }
            assertEquals(listOf("বাংলা ভাষা"), found("বাংলা"))
            assertEquals(listOf("http://192.168.1.1/"), found("192.168"))
        }

    @Test
    fun tagsAndFolders_areFoundBesideTheWords_andComeWithTheItem() =
        runBlocking<Unit> {
            val work = db.folders().insert(FolderEntity(name = "Work", createdAt = 1))
            val id = items.insert(scan("a").copy(folderId = work))
            val party = db.tags().insert(TagEntity(name = "100% 🎉"))
            items.link(id, party)
            items.insert(scan("b"))

            assertEquals(listOf("a"), found("🎉", tagIds = listOf(party)))
            assertEquals(listOf("a"), found("x", folderIds = listOf(work, 99)))
            assertEquals(listOf("b", "a"), found("b", tagIds = listOf(party)))
            assertEquals(emptyList<String>(), found("%"))
            val item = items.newest(limit = 1, folderId = work).first().single()
            assertEquals("Work", item.folder?.name)
            assertEquals(listOf("100% 🎉"), item.tags.map { it.name })
        }

    /** More than the 999 values an older SQLite takes in one statement. */
    @Test
    fun manyItems_areDeletedAndPutBackWithTheirTags() =
        runBlocking<Unit> {
            val tag = db.tags().insert(TagEntity(name = "many"))
            val ids = (1..1_200).map { items.insert(scan("c$it")).also { id -> items.link(id, tag) } }

            val taken = items.take(ids)
            assertEquals(0, items.count())
            items.putBack(taken)

            assertEquals(1_200, items.count())
            assertEquals(
                1_200,
                db
                    .tags()
                    .counts()
                    .first()
                    .single()
                    .items,
            )
        }
}
