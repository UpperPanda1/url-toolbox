package io.github.upperpanda1.urltoolbox.core.database

import app.cash.turbine.test
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class LibraryItemDaoTest {
    private val db = testDatabase()
    private val items = db.items()

    @After
    fun close() = db.close()

    private suspend fun contents(
        typed: String,
        kind: String? = null,
    ) = items
        .search(FtsQuery.of(typed) ?: FtsQuery.NOTHING, LikePattern.prefixOf(typed), LIMIT, kind)
        .first()
        .map { it.item.content }

    @Test
    fun insert_readsBackEveryColumn() =
        runTest {
            val full =
                LibraryItemEntity(
                    kind = "SHORT_LINK",
                    title = "Talk",
                    content = "https://spoo.me/abc",
                    contentType = "URL",
                    format = "QR_CODE",
                    cleanedUrl = "https://spoo.me/abc",
                    finalUrl = "https://example.com/talk",
                    verdict = "LOOKS_OKAY",
                    colorLabel = "teal",
                    isFavorite = true,
                    note = "slides",
                    source = "SHORTENER",
                    scanCount = 3,
                    createdAt = 10,
                    updatedAt = 20,
                    provider = "SPOO_ME",
                    longUrl = "https://example.com/talk",
                    alias = "abc",
                    expiresAt = 30,
                    styleJson = "{}",
                )
            val id = items.insert(full)
            items.get(id) shouldBe full.copy(id = id)
        }

    @Test
    fun recordScan_newText_isSavedOnce() =
        runTest {
            val saved = items.recordScan(scan("hello", at = 5))
            saved.scanCount shouldBe 1
            items.get(saved.id) shouldBe saved
            items.count() shouldBe 1
        }

    @Test
    fun recordScan_sameText_countsAgainRefreshesTheSnapshotAndKeepsWhatThePersonAdded() =
        runTest {
            val first = items.recordScan(scan("https://a.example", at = 5).copy(verdict = "CAUTION"))
            items.update(first.copy(title = "Mine", note = "n", isFavorite = true))
            val again =
                items.recordScan(
                    scan(
                        "https://a.example",
                        at = 9,
                    ).copy(contentType = "URL", verdict = "LOOKS_OKAY", source = "IMAGE"),
                )
            again.id shouldBe first.id
            again.scanCount shouldBe 2
            again.updatedAt shouldBe 9
            again.createdAt shouldBe 5
            again.verdict shouldBe "LOOKS_OKAY"
            again.contentType shouldBe "URL"
            again.source shouldBe "IMAGE"
            again.title shouldBe "Mine"
            again.note shouldBe "n"
            again.isFavorite shouldBe true
            items.get(first.id) shouldBe again
            items.count() shouldBe 1
        }

    @Test
    fun recordScan_sameTextOfAnotherKind_isNotADuplicate() =
        runTest {
            items.insert(scan("hello", kind = "GENERATED"))
            items.recordScan(scan("hello")).scanCount shouldBe 1
            items.count() shouldBe 2
        }

    @Test
    fun recordScan_textDifferingOnlyInCase_isNotADuplicate() =
        runTest {
            items.recordScan(scan("ABC"))
            items.recordScan(scan("abc")).scanCount shouldBe 1
        }

    @Test
    fun newest_emitsAfterEachWrite_mostRecentlyScannedFirst() =
        runTest {
            items.newest(LIMIT).test {
                awaitItem().shouldBeEmpty()
                items.recordScan(scan("one", at = 1))
                awaitItem().map { it.item.content } shouldContainExactly listOf("one")
                items.recordScan(scan("two", at = 2))
                awaitItem().map { it.item.content } shouldContainExactly listOf("two", "one")
                items.recordScan(scan("one", at = 3))
                awaitItem().map { it.item.content } shouldContainExactly listOf("one", "two")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun newest_listsEveryKind_andHonoursTheLimit() =
        runTest {
            repeat(3) { items.recordScan(scan("s$it", at = it.toLong())) }
            items.insert(scan("generated", kind = "GENERATED").copy(updatedAt = 9))
            items.newest(2).first().map { it.item.content } shouldContainExactly listOf("generated", "s2")
        }

    /** The count in the "Clear history" question must be what the delete then does. */
    @Test
    fun countUnkept_matchesWhatDeleteUnkeptDeletes() =
        runTest {
            val folder = db.folders().insert(FolderEntity(name = "F", createdAt = 1))
            val tag = db.tags().insert(TagEntity(name = "t"))
            items.recordScan(scan("plain"))
            items.insert(scan("made", kind = "GENERATED"))
            items.insert(scan("favourite").copy(isFavorite = true))
            items.insert(scan("filed").copy(folderId = folder))
            items.insert(scan("titled").copy(title = "x"))
            items.insert(scan("noted").copy(note = "x"))
            items.insert(scan("coloured").copy(colorLabel = "teal"))
            items.link(items.insert(scan("tagged")), tag)

            items.countUnkept("SCAN").first() shouldBe 1
            items.deleteUnkept("SCAN", Long.MAX_VALUE) shouldBe 1
            items.count() shouldBe 7
        }

    @Test
    fun search_findsWordsInTitleContentLinksAndNote_ignoringCaseAndAccents() =
        runTest {
            items.insert(scan("WIFI:S:Home;;").copy(title = "Café network"))
            items.insert(
                scan("https://bit.ly/x").copy(cleanedUrl = "https://bit.ly/x", finalUrl = "https://shop.example/deal"),
            )
            items.insert(scan("plain").copy(note = "Grüße from Berlin"))
            contents("cafe") shouldContainExactly listOf("WIFI:S:Home;;")
            contents("SHOP") shouldContainExactly listOf("https://bit.ly/x")
            contents("gru") shouldContainExactly listOf("plain")
            contents("home") shouldContainExactly listOf("WIFI:S:Home;;")
        }

    @Test
    fun search_needsEveryWord_andMatchesWordStarts() =
        runTest {
            items.insert(scan("conference badge scan"))
            items.insert(scan("conference lunch"))
            contents("conf bad") shouldContainExactly listOf("conference badge scan")
            contents("ference").shouldBeEmpty()
        }

    /** Bengali vowel signs and dots split a word; its pieces must still stand together. */
    @Test
    fun search_piecesOfAWord_areFoundOnlyTogether() =
        runTest {
            listOf("বাংলা ভাষা", "বল লাল", "http://192.168.1.1/", "10.1.192.5 168").forEach { items.insert(scan(it)) }
            contents("বাংলা") shouldContainExactly listOf("বাংলা ভাষা")
            contents("192.168") shouldContainExactly listOf("http://192.168.1.1/")
        }

    @Test
    fun search_aLetterWithAnAccent_isFoundHoweverItIsWritten() =
        runTest {
            items.insert(scan("Caf\u00E9 one"))
            items.insert(scan("Cafe\u0301 two"))
            listOf("caf\u00E9", "cafe\u0301", "CAFE").forEach { contents(it).size shouldBe 2 }
        }

    @Test
    fun search_findsByTheBeginningOfATagsOrFoldersName() =
        runTest {
            val work = db.folders().insert(FolderEntity(name = "Work", createdAt = 0))
            db.folders().insert(FolderEntity(name = "Events", parentId = work, createdAt = 0)).let {
                items.insert(scan("in events").copy(folderId = it))
            }
            items.insert(scan("in work").copy(folderId = work))
            val tagged = items.insert(scan("tagged"))
            listOf("100%", "🎉 party").forEach { items.link(tagged, db.tags().insert(TagEntity(name = it))) }
            items.link(items.insert(scan("other")), db.tags().insert(TagEntity(name = "100 things")))

            contents("wor") shouldContainExactly listOf("in work")
            contents("ork").shouldBeEmpty()
            contents("100%") shouldContainExactly listOf("tagged")
            contents("🎉") shouldContainExactly listOf("tagged")
            contents("_").shouldBeEmpty()
        }

    @Test
    fun search_canBeForOneKind_andSeesATagGivenMeanwhile() =
        runTest {
            val scanned = items.insert(scan("lemon", at = 1))
            items.insert(scan("lemon", at = 2, kind = "GENERATED"))
            contents("lemon").size shouldBe 2
            contents("lemon", kind = "SCAN").size shouldBe 1

            items.search(FtsQuery.of("conf")!!, "conf%", LIMIT).test {
                awaitItem().shouldBeEmpty()
                items.link(scanned, db.tags().insert(TagEntity(name = "Conference")))
                var found = awaitItem()
                while (found.isEmpty()) found = awaitItem()
                found.single().tags.map { it.name } shouldBe listOf("Conference")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun search_followsUpdatesAndDeletes() =
        runTest {
            val id = items.insert(scan("first"))
            items.update(items.get(id)!!.copy(title = "renamed"))
            contents("renamed") shouldContainExactly listOf("first")
            contents("first") shouldContainExactly listOf("first")
            items.delete(id) shouldBe 1
            contents("renamed").shouldBeEmpty()
            contents("first").shouldBeEmpty()
        }

    @Test
    fun search_inputThatLooksLikeQuerySyntax_isPlainText() =
        runTest {
            items.insert(scan("a OR b NEAR c"))
            contents("\"OR* -NEAR (") shouldContainExactly listOf("a OR b NEAR c")
        }

    @Test
    fun deleteUnkept_removesOnlyOldScansThatWereNotKept() =
        runTest {
            val folder = db.folders().insert(FolderEntity(name = "Work", createdAt = 0))
            val tag = db.tags().insert(TagEntity(name = "keep"))
            items.insert(scan("old", at = 1))
            items.insert(scan("recent", at = 100))
            items.insert(scan("generated", at = 1, kind = "GENERATED"))
            items.insert(scan("favourite", at = 1).copy(isFavorite = true))
            items.insert(scan("foldered", at = 1).copy(folderId = folder))
            items.insert(scan("titled", at = 1).copy(title = "t"))
            items.insert(scan("noted", at = 1).copy(note = "n"))
            items.insert(scan("labelled", at = 1).copy(colorLabel = "red"))
            val tagged = items.insert(scan("tagged", at = 1))
            items.link(tagged, tag)

            items.deleteUnkept("SCAN", before = 50) shouldBe 1

            items
                .newest(LIMIT)
                .first()
                .map { it.item.content }
                .toSet() shouldBe
                setOf("recent", "favourite", "foldered", "titled", "noted", "labelled", "tagged", "generated")
            items.count() shouldBe 8
        }

    @Test
    fun deleteUnkept_keepsAScanLastSeenExactlyAtTheCutoff() =
        runTest {
            items.insert(scan("edge", at = 50))
            items.deleteUnkept("SCAN", before = 50) shouldBe 0
        }

    @Test
    fun get_unknownId_isNull() =
        runTest {
            items.get(42) shouldBe null
            items.recordScan(scan("x")).id.shouldNotBeNull()
        }

    private companion object {
        const val LIMIT = 50
    }
}
