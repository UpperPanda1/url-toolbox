package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldContainExactly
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
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class RoomLibraryRepositoryTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private var now: Instant = Instant.parse("2026-12-22T08:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: java.time.ZoneId?) = this

            override fun instant() = now
        }
    private val repository = RoomLibraryRepository(db.items(), clock)
    private val browser = RoomLibraryBrowser(db)

    @After
    fun close() = db.close()

    private fun link(url: String) =
        NewScan(
            content = url,
            contentType = ContentType.URL,
            format = BarcodeFormat.QR_CODE,
            source = ItemSource.CAMERA,
            verdict = Verdict.LOOKS_OKAY,
            cleanedUrl = url.substringBefore('?'),
        )

    @Test
    fun save_newScan_keepsEveryField() =
        runTest {
            val saved = repository.save(link("https://a.example/?utm_source=x"))
            val at = now.toEpochMilli()
            saved shouldBe
                SavedItem(
                    id = saved.id,
                    kind = ItemKind.SCAN,
                    content = "https://a.example/?utm_source=x",
                    contentType = ContentType.URL,
                    format = BarcodeFormat.QR_CODE,
                    verdict = Verdict.LOOKS_OKAY,
                    cleanedUrl = "https://a.example/",
                    source = ItemSource.CAMERA,
                    scanCount = 1,
                    createdAt = at,
                    updatedAt = at,
                )
            saved.scannedBefore shouldBe false
        }

    @Test
    fun save_sameTextAgain_countsItAndMovesItToTheTop() =
        runTest {
            val first = repository.save(link("https://a.example"))
            now = now.plusSeconds(60)
            repository.save(link("https://b.example"))
            now = now.plusSeconds(60)
            val again = repository.save(link("https://a.example").copy(source = ItemSource.IMAGE))
            again.id shouldBe first.id
            again.scanCount shouldBe 2
            again.scannedBefore shouldBe true
            again.createdAt shouldBe first.createdAt
            again.updatedAt shouldBe now.toEpochMilli()
            again.source shouldBe ItemSource.IMAGE
            browser.items(Place.All, limit = 50).first().map { it.content } shouldContainExactly
                listOf("https://a.example", "https://b.example")
        }

    @Test
    fun save_textWithoutFormatOrVerdict_staysEmpty() =
        runTest {
            val saved =
                repository.save(
                    NewScan(
                        "hello",
                        ContentType.TEXT,
                        format = null,
                        source = ItemSource.SHARE,
                        verdict = null,
                        cleanedUrl = null,
                    ),
                )
            saved.format shouldBe null
            saved.verdict shouldBe null
            saved.cleanedUrl shouldBe null
        }

    @Test
    fun recent_honoursTheLimit() =
        runTest {
            repeat(3) {
                now = now.plusSeconds(1)
                repository.save(link("https://$it.example"))
            }
            browser.items(Place.All, limit = 2).first().map { it.content } shouldContainExactly
                listOf("https://2.example", "https://1.example")
        }

    @Test
    fun applyRetention_forever_deletesNothing() =
        runTest {
            repository.save(link("https://old.example"))
            now = now.plus(Duration.ofDays(10_000))
            repository.applyRetention(HistoryRetention.FOREVER) shouldBe 0
            browser.items(Place.All, limit = 50).first().size shouldBe 1
        }

    @Test
    fun applyRetention_thirtyDays_deletesScansLastSeenMoreThanThirtyDaysAgo() =
        runTest {
            repository.save(link("https://older.example"))
            now = now.plusMillis(1)
            repository.save(link("https://edge.example"))
            now = now.plus(Duration.ofDays(30))
            repository.applyRetention(HistoryRetention.DAYS_30) shouldBe 1
            browser.items(Place.All, limit = 50).first().map { it.content } shouldContainExactly
                listOf("https://edge.example")
        }

    @Test
    fun applyRetention_ninetyDays_usesNinetyDays() =
        runTest {
            repository.save(link("https://a.example"))
            now = now.plus(Duration.ofDays(60))
            repository.applyRetention(HistoryRetention.DAYS_90) shouldBe 0
            now = now.plus(Duration.ofDays(31))
            repository.applyRetention(HistoryRetention.DAYS_90) shouldBe 1
        }

    @Test
    fun applyRetention_neverDeletesAKeptScan() =
        runTest {
            val saved = repository.save(link("https://a.example"))
            db.items().update(db.items().get(saved.id)!!.copy(isFavorite = true))
            now = now.plus(Duration.ofDays(400))
            repository.applyRetention(HistoryRetention.DAYS_30) shouldBe 0
        }

    @Test
    fun storedNamesThisVersionDoesNotKnow_fallBackInsteadOfFailing() =
        runTest {
            db.items().insert(
                LibraryItemEntity(
                    kind = "SCAN",
                    content = "x",
                    contentType = "HOLOGRAM",
                    format = "QR_CODE_2030",
                    verdict = "MAYBE",
                    source = "TELEPATHY",
                    createdAt = 1,
                    updatedAt = 1,
                ),
            )
            val scan = browser.items(Place.All, limit = 50).first().single()
            scan.contentType shouldBe ContentType.TEXT
            scan.format shouldBe BarcodeFormat.OTHER
            scan.verdict shouldBe null
            scan.source shouldBe ItemSource.MANUAL
        }

    @Test
    fun recent_listsEveryKind() =
        runTest {
            val scan = repository.save(link("https://a.example"))
            db.items().insert(
                db.items().get(scan.id)!!.copy(id = 0, kind = "SHORT_LINK", updatedAt = scan.updatedAt + 1),
            )
            browser.items(Place.All, limit = 50).first().map { it.kind } shouldContainExactly
                listOf(ItemKind.SHORT_LINK, ItemKind.SCAN)
        }

    @Test
    fun delete_thenUndo_bringsBackTheSameItem() =
        runTest {
            val saved = repository.save(link("https://a.example"))
            db.items().update(db.items().get(saved.id)!!.copy(title = "Mine", isFavorite = true))
            val before = db.items().get(saved.id)

            val undo = browser.delete(setOf(saved.id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            browser.items(Place.All, limit = 50).first() shouldBe emptyList()
            undo.undo()

            db.items().get(saved.id) shouldBe before
        }

    @Test
    fun undo_afterTheSameCodeWasScannedAgain_makesOneItemOfBoth() =
        runTest {
            val first = repository.save(link("https://a.example"))
            db.items().update(db.items().get(first.id)!!.copy(title = "Mine", scanCount = 4))
            val undo = browser.delete(setOf(first.id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            now = now.plusSeconds(5)
            repository.save(link("https://a.example").copy(verdict = Verdict.CAUTION))

            undo.undo()

            val merged = browser.items(Place.All, limit = 50).first().single()
            merged.id shouldBe first.id
            merged.scanCount shouldBe 5
            merged.verdict shouldBe Verdict.CAUTION
            merged.createdAt shouldBe first.createdAt
            merged.updatedAt shouldBe now.toEpochMilli()
            db.items().get(first.id)!!.title shouldBe "Mine"
        }

    @Test
    fun find_isByTheExactText() =
        runTest {
            val saved = repository.save(link("https://a.example/Path"))

            repository.find("https://a.example/Path") shouldBe saved
            repository.find("https://a.example/path") shouldBe null
        }

    @Test
    fun delete_anItemThatIsGone_hasNothingToUndo() =
        runTest {
            browser.delete(setOf(42)) shouldBe DeleteResult.NothingThere
        }

    @Test
    fun clearHistory_onAFullPhone_isNull_insteadOfACrash() =
        runTest {
            val full =
                object : LibraryItemDao by db.items() {
                    override suspend fun deleteUnkept(
                        kind: String,
                        before: Long,
                    ) = throw SQLException("disk full")
                }
            RoomLibraryRepository(full, clock).clearHistory() shouldBe null
        }

    @Test
    fun clearHistory_deletesWhatWasntKept_andHistorySizeSaysHowMany() =
        runTest {
            repeat(3) { repository.save(link("https://$it.example")) }
            val kept = repository.save(link("https://kept.example"))
            db.items().update(db.items().get(kept.id)!!.copy(note = "keep"))

            repository.historySize().first() shouldBe 3
            repository.clearHistory() shouldBe 3

            browser.items(Place.All, limit = 50).first().map { it.id } shouldBe listOf(kept.id)
            repository.historySize().first() shouldBe 0
        }
}
