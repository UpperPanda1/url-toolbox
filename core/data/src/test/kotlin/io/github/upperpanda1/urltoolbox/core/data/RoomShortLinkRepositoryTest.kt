package io.github.upperpanda1.urltoolbox.core.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.database.FtsQuery
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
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
class RoomShortLinkRepositoryTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private var now: Instant = Instant.parse("2026-12-23T08:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant() = now
        }
    private val library = RoomLibraryRepository(db.items(), clock)
    private val browser = RoomLibraryBrowser(db.items())
    private val links = RoomShortLinkRepository(db.items(), clock)

    @After
    fun close() = db.close()

    private fun made(
        short: String = "https://spoo.me/x7Kq2a",
        long: String = "https://www.example.org/lemon",
        service: ShortenerId = ShortenerId.SPOO_ME,
        ending: String? = null,
    ) = NewShortLink(service, short, long, ending, Verdict.LOOKS_OKAY)

    @Test
    fun save_keepsEveryField() =
        runTest {
            val saved = links.save(made(ending = "x7Kq2a"))

            val at = now.toEpochMilli()
            saved shouldBe
                SavedItem(
                    id = saved.id,
                    kind = ItemKind.SHORT_LINK,
                    content = "https://spoo.me/x7Kq2a",
                    contentType = ContentType.URL,
                    format = null,
                    verdict = Verdict.LOOKS_OKAY,
                    cleanedUrl = null,
                    source = ItemSource.SHORTENER,
                    scanCount = 1,
                    createdAt = at,
                    updatedAt = at,
                    service = ShortenerId.SPOO_ME,
                    longUrl = "https://www.example.org/lemon",
                )
            browser.recent().first() shouldContainExactly listOf(saved)
            db.items().get(saved.id)?.alias shouldBe "x7Kq2a"
        }

    /** The index has the destination, or a short link could only be found by its own letters (plan F8). */
    @Test
    fun save_isFoundByAWordOfItsDestination() =
        runTest {
            val saved = links.save(made())

            db
                .items()
                .search(requireNotNull(FtsQuery.of("lemon")), 10)
                .first()
                .map { it.id } shouldContainExactly listOf(saved.id)
        }

    @Test
    fun save_sameShortLinkAgain_movesUpInsteadOfTwice() =
        runTest {
            val first = links.save(made())
            links.save(made(short = "https://spoo.me/other", long = "https://example.net/"))
            now = now.plusSeconds(60)

            val again = links.save(made())

            again.id shouldBe first.id
            again.createdAt shouldBe first.createdAt
            browser.recent().first().map { it.content } shouldContainExactly
                listOf("https://spoo.me/x7Kq2a", "https://spoo.me/other")
        }

    @Test
    fun find_newestOfThisServiceForThisLink_withoutAnOwnEnding() =
        runTest {
            links.save(made())
            now = now.plusSeconds(60)
            val newer = links.save(made(short = "https://spoo.me/newer"))
            now = now.plusSeconds(60)
            links.save(made(short = "https://spoo.me/lemon-tart", ending = "lemon-tart"))
            links.save(made(short = "https://is.gd/abc", service = ShortenerId.IS_GD))

            links.find(ShortenerId.SPOO_ME, "https://www.example.org/lemon")?.id shouldBe newer.id
            links.find(ShortenerId.IS_GD, "https://www.example.org/lemon")?.content shouldBe "https://is.gd/abc"
            links.find(ShortenerId.V_GD, "https://www.example.org/lemon").shouldBeNull()
            links.find(ShortenerId.SPOO_ME, "https://www.example.org/Lemon").shouldBeNull()
        }

    /** The person scanned that very short link: a scan isn't a link they made. */
    @Test
    fun find_ignoresScans() =
        runTest {
            library.save(
                NewScan("https://spoo.me/x7Kq2a", ContentType.URL, null, ItemSource.CAMERA, Verdict.UNKNOWN, null),
            )

            links.find(ShortenerId.SPOO_ME, "https://spoo.me/x7Kq2a").shouldBeNull()
            links.save(made())
            browser.recent().first().size shouldBe 2
        }

    @Test
    fun clearingAndExpiringScans_leavesShortLinksAlone() =
        runTest {
            links.save(made())
            now = now.plusSeconds(400L * 86_400)

            library.historySize().first() shouldBe 0
            library.clearHistory() shouldBe 0
            library.applyRetention(HistoryRetention.DAYS_30) shouldBe 0
            browser.recent().first().size shouldBe 1
        }

    @Test
    fun deleteAndUndo_bringsEverythingBack() =
        runTest {
            val saved = links.save(made())
            val row = db.items().get(saved.id)

            val undo = browser.delete(setOf(saved.id)).shouldNotBeNull()
            links.find(ShortenerId.SPOO_ME, "https://www.example.org/lemon").shouldBeNull()
            undo.undo()

            db.items().get(saved.id) shouldBe row
        }

    /** From a later version, say, after a phone-to-phone move. */
    @Test
    fun unknownService_stillLoads() =
        runTest {
            db.items().insert(
                LibraryItemEntity(
                    kind = "SHORT_LINK",
                    content = "https://new.example/a",
                    contentType = "URL",
                    source = "SHORTENER",
                    createdAt = 1,
                    updatedAt = 1,
                    provider = "SOMETHING_NEW",
                    longUrl = "https://example.org/",
                ),
            )

            val item = browser.recent().first().single()
            item.service.shouldBeNull()
            item.longUrl shouldBe "https://example.org/"
        }
}
