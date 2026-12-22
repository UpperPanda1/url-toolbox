package io.github.upperpanda1.urltoolbox.core.database

import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class FolderAndTagDaoTest {
    private val db = testDatabase()
    private val folders = db.folders()
    private val tags = db.tags()
    private val items = db.items()

    @After
    fun close() = db.close()

    private fun folder(
        name: String,
        parentId: Long? = null,
    ) = FolderEntity(name = name, parentId = parentId, createdAt = 0)

    @Test
    fun deletingAFolder_putsItsItemsBackInNoFolder() =
        runTest {
            val work = folders.insert(folder("Work"))
            val id = items.insert(scan("x").copy(folderId = work))
            folders.delete(folder("Work").copy(id = work))
            items.get(id)!!.folderId shouldBe null
            items.count() shouldBe 1
        }

    @Test
    fun deletingAParent_deletesItsSubfolders_andTheirItemsStay() =
        runTest {
            val work = folders.insert(folder("Work"))
            val events = folders.insert(folder("Events", parentId = work))
            val id = items.insert(scan("x").copy(folderId = events))
            folders.delete(folder("Work").copy(id = work))
            folders.all().first().shouldBeEmpty()
            items.get(id)!!.folderId shouldBe null
        }

    @Test
    fun aFolderName_isUniqueUnderOneParent_ignoringCase() =
        runTest {
            val work = folders.insert(folder("Work"))
            folders.insert(folder("Events", parentId = work))
            shouldThrowAny { folders.insert(folder("EVENTS", parentId = work)) }.message shouldContain "UNIQUE"
        }

    @Test
    fun theSameNameUnderDifferentParents_isAllowed() =
        runTest {
            val work = folders.insert(folder("Work"))
            val home = folders.insert(folder("Home"))
            folders.insert(folder("Events", parentId = work))
            folders.insert(folder("Events", parentId = home))
            folders.all().first() shouldHaveSize 4
        }

    @Test
    fun rootNames_areNotCheckedByTheSchema_theRepositoryMustRefuseDuplicates() =
        runTest {
            folders.insert(folder("Work"))
            folders.insert(folder("work"))
            folders.all().first() shouldHaveSize 2
        }

    @Test
    fun aTagName_isUniqueIgnoringCase() =
        runTest {
            tags.insert(TagEntity(name = "wifi"))
            shouldThrowAny { tags.insert(TagEntity(name = "WiFi")) }.message shouldContain "UNIQUE"
        }

    @Test
    fun deletingATag_removesItFromItems_andTheItemsStay() =
        runTest {
            val wifi = tags.insert(TagEntity(name = "wifi"))
            val work = tags.insert(TagEntity(name = "work"))
            val id = items.insert(scan("x"))
            tags.link(LibraryItemTagEntity(id, wifi))
            tags.link(LibraryItemTagEntity(id, work))
            tags.delete(TagEntity(id = wifi, name = "wifi"))
            tags.tagsOf(id).map { it.name } shouldContainExactly listOf("work")
            items.count() shouldBe 1
        }

    @Test
    fun deletingAnItem_removesItsTagLinks() =
        runTest {
            val wifi = tags.insert(TagEntity(name = "wifi"))
            val id = items.insert(scan("x"))
            tags.link(LibraryItemTagEntity(id, wifi))
            items.delete(id) shouldBe 1
            tags.tagsOf(id).shouldBeEmpty()
            tags.insert(TagEntity(name = "other")) // the tag itself stays: its name is still taken
            shouldThrowAny { tags.insert(TagEntity(name = "wifi")) }
        }

    @Test
    fun linkingToAMissingItem_isRefused() =
        runTest {
            val wifi = tags.insert(TagEntity(name = "wifi"))
            shouldThrowAny { tags.link(LibraryItemTagEntity(99, wifi)) }.message shouldContain "FOREIGN KEY"
        }
}
