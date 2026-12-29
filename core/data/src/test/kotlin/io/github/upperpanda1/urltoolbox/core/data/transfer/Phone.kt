package io.github.upperpanda1.urltoolbox.core.data.transfer

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.data.RoomKeptLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomLibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomMadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomOrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** One for all tests: it takes a second to build. Needs `OkHttp.initialize` first. */
private val engine by lazy { UrlEngineFactory.create() }

/** A phone with a library of its own, filled the way the app does it. */
internal class Phone {
    val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()

    /** Called whenever the app looks at the clock. */
    var onClock: () -> Unit = {}
    var now: Instant = Instant.parse("2026-12-27T10:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant() = now.also { onClock() }
        }
    var retention = HistoryRetention.FOREVER
    private val read = ReadCode({ engine }, Dispatchers.Default)
    val organise = RoomOrganiseRepository(db, clock)
    val library = RoomLibraryRepository(db.items(), clock)
    val codes = RoomMadeCodeRepository(db.items(), clock)
    val kept = RoomKeptLinkRepository(db.items(), clock)
    val links = RoomShortLinkRepository(db.items(), clock)
    val transfer = RoomLibraryTransfer(db, read, { retention }, clock, Dispatchers.Default)

    /** A scan as the scanner saves it, with everything the check says. */
    suspend fun reallyScan(
        content: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ): Long {
        val (payload, inspection) = read(content, format)
        val scan = NewScan(content, payload.type, format, ItemSource.IMAGE, inspection?.verdict, inspection?.cleanedUrl)
        return library.save(scan).id
    }

    suspend fun scan(
        content: String,
        type: ContentType = ContentType.TEXT,
    ): Long = library.save(NewScan(content, type, BarcodeFormat.QR_CODE, ItemSource.CAMERA, null, null)).id

    suspend fun folder(
        name: String,
        parentId: Long? = null,
    ): Long = organise.createFolder(name, parentId).shouldBeInstanceOf<NameResult.Done>().id

    suspend fun export(): ByteArray = transfer.export().shouldNotBeNull().bytes

    suspend fun look(file: ByteArray): FileReading.Ready = transfer.read(file).shouldBeInstanceOf<FileReading.Ready>()

    suspend fun import(file: ByteArray): Imported = look(file).import().shouldNotBeNull()

    /** Everything in the library, without the numbers the database gave it. */
    suspend fun everything(): List<String> {
        val folders = db.folders().all()
        val items =
            db.items().all().map { (item, folder, tags) ->
                val parent = folders.firstOrNull { it.id == folder?.parentId }?.name
                "${item.copy(id = 0, folderId = null)} in $parent/${folder?.name} ${tags.map { it.name }.sorted()}"
            }
        return items.sorted() +
            folders.map { "folder ${folders.firstOrNull { f -> f.id == it.parentId }?.name}/${it.name}" }.sorted() +
            db
                .tags()
                .all()
                .map { "tag ${it.name}" }
                .sorted()
    }
}

internal fun ByteArray.ours(): LibraryFile = decode(this).shouldBeInstanceOf<Decoded.Ours>().file
