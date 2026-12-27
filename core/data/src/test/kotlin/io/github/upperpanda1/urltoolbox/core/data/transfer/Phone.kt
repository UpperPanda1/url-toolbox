package io.github.upperpanda1.urltoolbox.core.data.transfer

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.RoomLibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomMadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomOrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** A phone with a library of its own, filled the way the app does it. */
internal class Phone {
    val db =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    var now: Instant = Instant.parse("2026-12-27T10:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant() = now
        }
    val organise = RoomOrganiseRepository(db, clock)
    val library = RoomLibraryRepository(db.items(), clock)
    val codes = RoomMadeCodeRepository(db.items(), clock)
    val links = RoomShortLinkRepository(db.items(), clock)
    val transfer = RoomLibraryTransfer(db, clock, Dispatchers.Default)

    suspend fun scan(
        content: String,
        type: ContentType = ContentType.TEXT,
    ): Long = library.save(NewScan(content, type, BarcodeFormat.QR_CODE, ItemSource.CAMERA, null, null)).id

    suspend fun folder(
        name: String,
        parentId: Long? = null,
    ): Long = organise.createFolder(name, parentId).shouldBeInstanceOf<NameResult.Done>().id

    suspend fun export(): ByteArray = transfer.export().shouldNotBeNull()
}

internal fun ByteArray.ours(): LibraryFile = decode(this).shouldBeInstanceOf<Decoded.Ours>().file
