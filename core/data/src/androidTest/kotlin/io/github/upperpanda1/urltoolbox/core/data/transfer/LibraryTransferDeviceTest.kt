package io.github.upperpanda1.urltoolbox.core.data.transfer

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.data.RoomLibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomOrganiseRepository
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Out of one library and into another, with Android's own SQLite, dates and regular expressions. */
@RunWith(AndroidJUnit4::class)
class LibraryTransferDeviceTest {
    /** Standing still: when a folder was made isn't in a file, and would differ. */
    private val clock = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC)
    private val old = library()
    private val new = library()
    private val engine by lazy { UrlEngineFactory.create() }

    private fun library() =
        Room
            .inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().targetContext,
                LibraryDatabase::class.java,
            ).setDriver(AndroidSQLiteDriver())
            .build()

    private fun LibraryDatabase.transfer() =
        RoomLibraryTransfer(
            this,
            ReadCode({ engine }, Dispatchers.Default),
            { HistoryRetention.FOREVER },
            clock,
            Dispatchers.Default,
        )

    /** Without the control character: the emulator's report can't hold one, and is lost with it. */
    private suspend fun LibraryDatabase.everything() = items().all().joinToString("\n").replace("\u0001", "(1)")

    @After
    fun close() = listOf(old, new).forEach { it.close() }

    @Test
    fun whatIsExported_comesInAsItWas_andOnlyOnce() =
        runBlocking<Unit> {
            val link = "https://www.example.org/a?id=1&utm_source=x"
            val cleaned = "https://www.example.org/a?id=1"
            val verdict = engine.inspectOffline(link).verdict
            val scans = RoomLibraryRepository(old.items(), clock)
            val scan = NewScan(link, ContentType.URL, BarcodeFormat.QR_CODE, ItemSource.CAMERA, verdict, cleaned)
            val id = scans.save(scan).id
            scans.save(scan.copy(content = "বাংলা 🐛 \"\\\u0001", ContentType.TEXT, verdict = null, cleanedUrl = null))
            with(RoomOrganiseRepository(old, clock)) {
                val work = createFolder("Work") as NameResult.Done
                move(setOf(id), (createFolder("Événements", work.id) as NameResult.Done).id)
                setLabel(id, "রাতের খাবার", LabelColor.TEAL)
                changeTags(setOf(id), listOf("to read", "Ünused"), emptySet())
            }

            val file = checkNotNull(old.transfer().export())
            val reading = new.transfer().read(file.bytes) as FileReading.Ready
            assertEquals(Imported(2), reading.import())
            assertEquals(Imported(0), (new.transfer().read(file.bytes) as FileReading.Ready).import())
            assertEquals(old.everything(), new.everything())
            assertEquals(old.folders().all().map { it.name }, new.folders().all().map { it.name })
        }

    /** The JDK takes text apart by halves of a letter where Android's regular expressions go by whole ones. */
    @Test
    fun halfAnEmoji_comesBackAsItWas() {
        for (text in listOf("\uD83D", "a\uDE00b", "\uD83D\uD83D\uDE00\uDE00", "\uD83D\uDE00")) {
            val file = LibraryFile(app = APP, version = VERSION, items = listOf(FileItem(content = text)))
            assertEquals(Decoded.Ours(file), decode(file.encode()))
        }
    }
}
