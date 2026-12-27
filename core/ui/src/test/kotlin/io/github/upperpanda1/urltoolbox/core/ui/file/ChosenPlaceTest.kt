package io.github.upperpanda1.urltoolbox.core.ui.file

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 37])
class ChosenPlaceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uri = Uri.parse("content://files.example/document/1")
    private val place = ChosenPlace(context)
    private lateinit var files: Files

    @Before
    fun setUp() {
        files = Robolectric.setupContentProvider(Files::class.java, "files.example")
        files.file.writeText(BEFORE)
    }

    private fun writeChecked(text: String) = runBlocking { place.writeChecked(uri) { text.toByteArray() } }

    private fun read(limit: Int) = runBlocking { place.read(uri, limit) }

    @Test
    fun aShorterFile_replacesALongerOne() {
        writeChecked("short") shouldBe Written.CHECKED
        files.file.readText() shouldBe "short"
        files.isDeleted shouldBe false
    }

    @Test
    fun anAppThatRefusesToTruncate_isAskedOnceMore() {
        files.file.writeText("")
        files.onOpen = { mode -> require(mode != "wt") { "no such mode" } }
        writeChecked("short") shouldBe Written.CHECKED
        files.file.readText() shouldBe "short"
    }

    /** Then the end of the longer file is still behind the shorter one. */
    @Test
    fun anAppThatDoesNotTruncate_isNoticed() {
        files.truncates = false
        writeChecked("short") shouldBe Written.UNSURE
    }

    /** It may only be late, as a cloud can be, and the file whole: deleting it would be the real loss. */
    @Test
    fun aPlaceThatGivesBackLess_isNoticed_andTheFileStays() {
        files.file.writeText("")
        files.loses = 3
        writeChecked("short") shouldBe Written.UNSURE
        files.isDeleted shouldBe false
    }

    @Test
    fun aPlaceThatDoesNotOpen_isLeftAlone() {
        val faults = listOf(FileNotFoundException("gone"), SecurityException("not yours"), IllegalStateException("bug"))
        for (fault in faults) {
            files.onOpen = { throw fault }
            writeChecked("short") shouldBe Written.FAILED
            read(limit = 10) shouldBe PlaceReading.Failed
        }
        files.isDeleted shouldBe false
        files.file.readText() shouldBe BEFORE
    }

    /** Android has made the file before the app gets the place: empty, it would look like a copy. */
    @Test
    fun aNewFile_thatCouldNotBeWritten_goes() {
        files.file.writeText("")
        files.isFull = true
        writeChecked("short") shouldBe Written.FAILED
        files.isDeleted shouldBe true
    }

    @Test
    fun aNewFile_forWhichThereIsNothing_goes() {
        files.file.writeText("")
        runBlocking { place.writeChecked(uri) { null } } shouldBe Written.FAILED
        files.isDeleted shouldBe true
    }

    /** An older copy that the reader chose to replace is theirs, whatever has become of it. */
    @Test
    fun anOlderFile_isNeverDeleted() {
        files.isFull = true
        writeChecked("short") shouldBe Written.FAILED
        runBlocking { place.writeChecked(uri) { null } } shouldBe Written.FAILED
        files.isDeleted shouldBe false
        files.file.readText() shouldBe BEFORE
    }

    @Test
    fun aPlaceWithNothingBehindIt_isAFailure() {
        files.isEmptyHanded = true
        writeChecked("short") shouldBe Written.FAILED
        read(limit = 10) shouldBe PlaceReading.Failed
        shouldThrow<IOException> { place.write(uri) {} }
    }

    @Test
    fun anAppThatCantDelete_isNoReasonToStop() {
        files.file.writeText("")
        files.isFull = true
        files.canDelete = false
        writeChecked("short") shouldBe Written.FAILED
    }

    @Test
    fun read_takesWhatIsThere_upToTheLimit() {
        files.file.writeText("12345")
        read(limit = 5).shouldBeInstanceOf<PlaceReading.Bytes>().bytes.decodeToString() shouldBe "12345"
        read(limit = 4) shouldBe PlaceReading.TooMuch
        files.file.writeText("")
        read(limit = 4).shouldBeInstanceOf<PlaceReading.Bytes>().bytes.size shouldBe 0
    }

    @Test
    fun cancelledWhileWriting_aNewFileGoes() {
        files.file.writeText("")
        cancelAtOpening("wt")
        files.isDeleted shouldBe true
        files.file.length() shouldBe 0
    }

    /** While a slow place still says what it has. */
    @Test
    fun cancelledAtTheFirstLook_aNewFileGoes() {
        files.file.writeText("")
        cancelAtOpening("r")
        files.isDeleted shouldBe true
    }

    @Test
    fun cancelledBeforeThereIsAnythingToWrite_aNewFileGoes() {
        files.file.writeText("")
        runBlocking {
            val job = async { place.writeChecked(uri) { awaitCancellation() } }
            while (files.modes.isEmpty()) delay(5)
            job.cancelAndJoin()
        }
        files.isDeleted shouldBe true
    }

    @Test
    fun cancelledWhileReadingAgain_aNewFileGoes() {
        files.file.writeText("")
        cancelAtOpening("r", time = 2)
        files.isDeleted shouldBe true
    }

    private fun cancelAtOpening(
        mode: String,
        time: Int = 1,
    ) = runBlocking {
        lateinit var stop: () -> Unit
        files.onOpen = { if (it == mode && files.modes.count { m -> m == mode } == time) stop() }
        val job = async { place.writeChecked(uri) { ByteArray(1_000_000) } }
        stop = { job.cancel() }
        shouldThrow<CancellationException> { job.await() }
    }

    /** An app that keeps files, as the one behind Android's window, with the faults such apps can have. */
    class Files : ContentProvider() {
        val file: File = File.createTempFile("chosen", null)
        val modes = mutableListOf<String>()
        var onOpen: (String) -> Unit = {}
        var truncates = true
        var loses = 0
        var isEmptyHanded = false
        var isFull = false
        var canDelete = true
        var isDeleted = false

        override fun openFile(
            uri: Uri,
            mode: String,
        ): ParcelFileDescriptor? {
            modes += mode
            onOpen(mode)
            if (isEmptyHanded) return null
            if (mode == "r" && loses > 0) file.writeBytes(file.readBytes().dropLast(loses).toByteArray())
            // Before Android 10 a plain "w" truncated, too, so the flags are written out.
            val flags =
                when {
                    // Every write to it fails, as on a full phone.
                    mode == "r" || isFull -> ParcelFileDescriptor.MODE_READ_ONLY
                    mode == "wt" && truncates -> WRITE or ParcelFileDescriptor.MODE_TRUNCATE
                    else -> WRITE
                }
            return ParcelFileDescriptor.open(file, flags)
        }

        /** `DocumentsContract.deleteDocument` arrives here. */
        override fun call(
            method: String,
            arg: String?,
            extras: Bundle?,
        ): Bundle? {
            if (method == "android:deleteDocument") {
                if (!canDelete) throw UnsupportedOperationException("can't delete")
                isDeleted = true
            }
            return Bundle()
        }

        override fun onCreate() = true

        override fun getType(uri: Uri): String? = null

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        private companion object {
            const val WRITE = ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE
        }
    }

    private companion object {
        const val BEFORE = "something much longer that was here before"
    }
}
