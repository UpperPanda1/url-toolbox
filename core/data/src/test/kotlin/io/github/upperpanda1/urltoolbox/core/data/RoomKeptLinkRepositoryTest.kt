package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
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
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class RoomKeptLinkRepositoryTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private var now: Instant = Instant.parse("2026-12-29T08:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant() = now
        }
    private val library = RoomLibraryRepository(db.items(), clock)
    private val browser = RoomLibraryBrowser(db)
    private val links = RoomKeptLinkRepository(db.items(), clock)

    @After
    fun close() = db.close()

    private suspend fun keep(
        link: String = LEMON,
        verdict: Verdict = Verdict.LOOKS_OKAY,
    ) = links.keep(link, verdict).shouldNotBeNull()

    private suspend fun everything() = browser.items(Place.All, limit = 50).first()

    private suspend fun verdictOf(id: Long) = db.items().get(id)?.verdict

    @Test
    fun keep_savesTheLinkAsItIs() =
        runTest {
            val kept = keep()

            val at = now.toEpochMilli()
            kept shouldBe
                SavedItem(
                    id = kept.id,
                    kind = ItemKind.LINK,
                    content = LEMON,
                    contentType = ContentType.URL,
                    format = null,
                    verdict = Verdict.LOOKS_OKAY,
                    cleanedUrl = null,
                    source = ItemSource.MANUAL,
                    scanCount = 1,
                    createdAt = at,
                    updatedAt = at,
                )
            everything() shouldContainExactly listOf(kept)
            browser.kinds.first() shouldBe setOf(ItemKind.LINK)
        }

    /** As for a scan of the same text: of an address nothing was found out, so there is nothing to say. */
    @Test
    fun keep_aLinkThatIsNoWebLink_hasItsOwnType_andNoVerdict() =
        runTest {
            val kept = keep("mailto:ada@example.org", Verdict.UNKNOWN)

            kept.contentType shouldBe ContentType.EMAIL
            kept.verdict.shouldBeNull()
        }

    @Test
    fun keepAgain_isTheSameItem_onTop_withItsLabel() =
        runTest {
            val first = keep()
            db.items().setLabel(first.id, "Tart", null)
            now = now.plusSeconds(60)
            val other = keep("https://www.example.org/lime")
            now = now.plusSeconds(60)

            val again = keep(verdict = Verdict.CAUTION)

            again.id shouldBe first.id
            again.title shouldBe "Tart"
            again.verdict shouldBe Verdict.CAUTION
            again.createdAt shouldBe first.createdAt
            everything().map { it.id } shouldContainExactly listOf(first.id, other.id)
        }

    @Test
    fun saved_followsTheLibrary() =
        runTest {
            links.saved(LEMON).test {
                awaitItem().shouldBeNull()
                val kept = keep()
                awaitItem() shouldBe kept.id
                keep("https://www.example.org/lime")
                expectNoEvents()

                val undo = browser.delete(setOf(kept.id)).shouldBeInstanceOf<DeleteResult.Done>().undo
                awaitItem().shouldBeNull()
                undo.undo()
                awaitItem() shouldBe kept.id
            }
        }

    /** Whatever it was saved as, it is there; of several the kept link counts, which nothing deletes by itself. */
    @Test
    fun saved_alsoAsAnotherKind_butTheKeptOneFirst() =
        runTest {
            val scan = library.save(scan(LEMON)).id
            links.saved(LEMON).first() shouldBe scan
            RoomMadeCodeRepository(db.items(), clock)
                .save(NewMadeCode(LEMON, ContentType.URL, Verdict.LOOKS_OKAY, QrLook.CANDY))

            val kept = keep().id

            links.saved(LEMON).first() shouldBe kept
        }

    /** "See in Check" on a scan: what Check then shows is the scan's link without its tracking parts. */
    @Test
    fun saved_asAScanWithTrackingPartsToo() =
        runTest {
            val scan = library.save(scan("$LEMON?utm_source=x", cleaned = LEMON)).id

            links.saved(LEMON).first() shouldBe scan
            links.saved("https://www.example.org/lime").first().shouldBeNull()
        }

    @Test
    fun clearHistoryAndRetention_leaveKeptLinks() =
        runTest {
            val kept = keep()
            now = now.plusSeconds(400L * 24 * 3600)

            library.historySize().first() shouldBe 0
            library.clearHistory() shouldBe 0
            library.applyRetention(HistoryRetention.DAYS_30) shouldBe 0
            everything() shouldContainExactly listOf(kept)
        }

    @Test
    fun search_findsIt() =
        runTest {
            val kept = keep()

            browser.search("lemon", limit = 50).first() shouldContainExactly listOf(kept)
            browser.search("lemon", ItemKind.SCAN, limit = 50).first().shouldBeEmpty()
        }

    /** VirusTotal was asked after the link was kept: the row may not go on saying "Looks okay". */
    @Test
    fun warn_makesTheVerdictWorse_neverBetter_andOnlyOfKeptLinks() =
        runTest {
            val kept = keep().id
            val scan = library.save(scan(LEMON)).id

            links.warn(LEMON, Verdict.DANGER)
            verdictOf(kept) shouldBe "DANGER"
            links.warn(LEMON, Verdict.CAUTION)
            verdictOf(kept) shouldBe "DANGER"
            links.warn(LEMON, Verdict.LOOKS_OKAY)
            verdictOf(kept) shouldBe "DANGER"

            verdictOf(scan).shouldBeNull()
            everything().first { it.id == kept }.updatedAt shouldBe now.toEpochMilli()
        }

    @Test
    fun aFullPhone_isNoSavedItem_andNoCrash() =
        runTest {
            val full =
                object : LibraryItemDao by db.items() {
                    override suspend fun recordLink(link: LibraryItemEntity) = throw SQLException("disk full")

                    override suspend fun warn(
                        content: String,
                        verdict: String,
                        milder: List<String>,
                    ) = throw SQLException("disk full")
                }

            RoomKeptLinkRepository(full, clock).run {
                keep(LEMON, Verdict.LOOKS_OKAY).shouldBeNull()
                warn(LEMON, Verdict.DANGER)
            }
        }

    private fun scan(
        content: String,
        cleaned: String? = null,
    ) = NewScan(content, ContentType.URL, BarcodeFormat.QR_CODE, ItemSource.CAMERA, null, cleaned)

    private companion object {
        const val LEMON = "https://www.example.org/lemon"
    }
}
