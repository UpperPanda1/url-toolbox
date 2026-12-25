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
class RoomMadeCodeRepositoryTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private var now: Instant = Instant.parse("2026-12-24T08:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant() = now
        }
    private val library = RoomLibraryRepository(db.items(), clock)
    private val browser = RoomLibraryBrowser(db)
    private val codes = RoomMadeCodeRepository(db.items(), clock)

    @After
    fun close() = db.close()

    private suspend fun save(
        text: String = LEMON,
        look: QrLook = QrLook.CANDY,
    ) = codes.save(NewMadeCode(text, ContentType.URL, Verdict.LOOKS_OKAY, look)).shouldNotBeNull()

    @Test
    fun save_keepsEveryField() =
        runTest {
            val saved = save()

            val at = now.toEpochMilli()
            saved shouldBe
                SavedItem(
                    id = saved.id,
                    kind = ItemKind.GENERATED,
                    content = LEMON,
                    contentType = ContentType.URL,
                    format = BarcodeFormat.QR_CODE,
                    verdict = Verdict.LOOKS_OKAY,
                    cleanedUrl = null,
                    source = ItemSource.GENERATOR,
                    scanCount = 1,
                    createdAt = at,
                    updatedAt = at,
                    look = QrLook.CANDY,
                )
            browser.items(Place.All, limit = 50).first() shouldContainExactly listOf(saved)
            db.items().get(saved.id)?.styleJson shouldBe """{"look":"CANDY"}"""
        }

    /** Another look for the same text isn't another code. What the person added to the item stays. */
    @Test
    fun save_sameTextAgain_updatesTheLookAndKeepsTheRest() =
        runTest {
            val first = save()
            db.items().update(db.items().get(first.id)!!.copy(title = "Tart", isFavorite = true))
            now = now.plusSeconds(60)

            val again = save(look = QrLook.TILES)

            again.id shouldBe first.id
            again.look shouldBe QrLook.TILES
            again.createdAt shouldBe first.createdAt
            again.updatedAt shouldBe now.toEpochMilli()
            again.scanCount shouldBe 1
            db.items().get(first.id)!!.let { it.title to it.isFavorite } shouldBe ("Tart" to true)
        }

    @Test
    fun save_aTextThatWasScanned_isAnItemOfItsOwn() =
        runTest {
            library.save(NewScan(LEMON, ContentType.URL, BarcodeFormat.QR_CODE, ItemSource.CAMERA, null, null))

            save()

            browser.items(Place.All, limit = 50).first().map { it.kind } shouldContainExactly
                listOf(ItemKind.GENERATED, ItemKind.SCAN)
            browser.items(Place.All, limit = 50).first().map { it.look } shouldContainExactly listOf(QrLook.CANDY, null)
        }

    @Test
    fun clearHistoryAndRetention_leaveMadeCodes() =
        runTest {
            val saved = save()
            now = now.plusSeconds(400L * 24 * 3600)

            library.historySize().first() shouldBe 0
            library.clearHistory() shouldBe 0
            library.applyRetention(HistoryRetention.DAYS_30) shouldBe 0
            browser.items(Place.All, limit = 50).first() shouldContainExactly listOf(saved)
        }

    @Test
    fun deleteAndUndo_bringTheLookBack() =
        runTest {
            val saved = save(look = QrLook.TILES)

            val undo = browser.delete(setOf(saved.id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            browser.items(Place.All, limit = 50).first().shouldBeEmpty()
            undo.undo()

            browser.items(Place.All, limit = 50).first() shouldContainExactly listOf(saved)
        }

    /** Saved again with another look before Undo: the newer look is the one they last chose. */
    @Test
    fun undo_afterSavingItAgain_keepsTheNewerLook() =
        runTest {
            val saved = save(look = QrLook.CLASSIC)
            val undo = browser.delete(setOf(saved.id)).shouldBeInstanceOf<DeleteResult.Done>().undo
            save(look = QrLook.CANDY)

            undo.undo()

            browser.items(Place.All, limit = 50).first().map { it.look } shouldContainExactly listOf(QrLook.CANDY)
        }

    @Test
    fun aLookThisVersionDoesNotKnow_isClassic() =
        runTest {
            val saved = save()
            for (style in listOf("""{"look":"GLITTER"}""", """{"look":3}""", "{}", "[", "", null)) {
                db.items().update(db.items().get(saved.id)!!.copy(styleJson = style))

                browser
                    .items(Place.All, limit = 50)
                    .first()
                    .single()
                    .look shouldBe QrLook.CLASSIC
            }
        }

    @Test
    fun aFullPhone_isNoSavedItem_andNoCrash() =
        runTest {
            val full =
                object : LibraryItemDao by db.items() {
                    override suspend fun recordMadeCode(code: LibraryItemEntity) = throw SQLException("disk full")
                }

            RoomMadeCodeRepository(full, clock)
                .save(NewMadeCode("a", ContentType.TEXT, null, QrLook.CLASSIC))
                .shouldBeNull()
        }

    private companion object {
        const val LEMON = "https://www.example.org/lemon"
    }
}
