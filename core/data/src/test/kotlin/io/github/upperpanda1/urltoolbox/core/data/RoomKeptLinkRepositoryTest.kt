package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.database.JudgedItem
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
import kotlinx.coroutines.flow.flow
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
                awaitItem()?.itemId shouldBe kept.id
                keep("https://www.example.org/lime")
                expectNoEvents()

                val undo = browser.delete(setOf(kept.id)).shouldBeInstanceOf<DeleteResult.Done>().undo
                awaitItem().shouldBeNull()
                undo.undo()
                awaitItem()?.itemId shouldBe kept.id
            }
        }

    /** Whatever it was saved as, it is there; of several the kept link counts, which nothing deletes by itself. */
    @Test
    fun saved_alsoAsAnotherKind_butTheKeptOneFirst() =
        runTest {
            val scan = library.save(scan(LEMON)).id
            links.saved(LEMON).first() shouldBe SavedLink(scan, null)
            RoomMadeCodeRepository(db.items(), clock)
                .save(NewMadeCode(LEMON, ContentType.URL, Verdict.LOOKS_OKAY, QrLook.CANDY))

            val kept = keep().id

            links.saved(LEMON).first() shouldBe SavedLink(kept, Verdict.LOOKS_OKAY)
        }

    /** "See in Check" on a scan: what Check then shows is the scan's link without its tracking parts. */
    @Test
    fun saved_asAScanWithTrackingPartsToo() =
        runTest {
            val scan = library.save(scan("$LEMON?utm_source=x", cleaned = LEMON)).id

            links.saved(LEMON).first() shouldBe SavedLink(scan, null)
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

    /** VirusTotal was asked after the link was saved: the row may not go on saying "Looks okay". */
    @Test
    fun warn_makesTheVerdictWorse_neverBetter() =
        runTest {
            val kept = keep().id
            val scan = library.save(scan("$LEMON?utm_source=x", LEMON, Verdict.LOOKS_OKAY)).id
            val other = library.save(scan("$LEMON/2", verdict = Verdict.LOOKS_OKAY)).id

            for (verdict in listOf(Verdict.DANGER, Verdict.CAUTION, Verdict.LOOKS_OKAY)) {
                links.warn(LEMON, verdict)
                listOf(kept, scan).map { verdictOf(it) } shouldContainExactly listOf("DANGER", "DANGER")
            }

            verdictOf(other) shouldBe "LOOKS_OKAY"
            links.saved(LEMON).first() shouldBe SavedLink(kept, Verdict.DANGER)
            everything().first { it.id == kept }.updatedAt shouldBe now.toEpochMilli()
        }

    /** Deleted with its warning, saved again while offline, and then brought back. */
    @Test
    fun undo_afterSavingItAgain_keepsTheWarning() =
        runTest {
            val undo =
                browser.delete(setOf(keep(verdict = Verdict.DANGER).id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            keep()

            undo.undo()

            everything().map { it.verdict } shouldContainExactly listOf(Verdict.DANGER)
        }

    @Test
    fun aLibraryThatCantBeRead_isNoReasonNotToCheck() =
        runTest {
            val broken =
                object : LibraryItemDao by db.items() {
                    override fun watchLink(link: String) = flow<JudgedItem?> { throw SQLException("damaged") }
                }

            RoomKeptLinkRepository(broken, clock).saved(LEMON).first().shouldBeNull()
        }

    @Test
    fun aFullPhone_isNoSavedItem_andNoCrash() =
        runTest {
            val full =
                object : LibraryItemDao by db.items() {
                    override suspend fun recordLink(link: LibraryItemEntity) = throw SQLException("disk full")

                    override suspend fun warn(
                        link: String,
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
        verdict: Verdict? = null,
    ) = NewScan(content, ContentType.URL, BarcodeFormat.QR_CODE, ItemSource.CAMERA, verdict, cleaned)

    private companion object {
        const val LEMON = "https://www.example.org/lemon"
    }
}
