package io.github.upperpanda1.urltoolbox.core.ui.file

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

/** What came of reading a place. */
sealed interface PlaceReading {
    class Bytes(
        val bytes: ByteArray,
    ) : PlaceReading

    data object TooMuch : PlaceReading

    /** The place is gone, say, or the app it belongs to has a fault. */
    data object Failed : PlaceReading
}

/** Reads and writes the places that Android's own windows for files give. */
class ChosenPlace(
    context: Context,
) {
    private val resolver = context.contentResolver

    /**
     * Replaces what is there. Not for the main thread.
     *
     * @throws IOException when it can't be written. The place can belong to any app, whose faults come as other
     * exceptions: call it inside [onDisk].
     */
    fun write(
        place: Uri,
        write: (OutputStream) -> Unit,
    ) = open(place).use(write)

    /**
     * Writes [bytes] and reads them again: true only when the place holds them and nothing else. Otherwise, and when
     * this is cancelled half way, what was begun there is deleted if its app allows that.
     */
    suspend fun writeChecked(
        place: Uri,
        bytes: ByteArray,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val stream = onDisk { open(place) } ?: return@withContext false
            val isThere =
                onDisk {
                    stream.use { it.writeWhile(bytes) { isActive } }
                    isActive && (readUpTo(place, bytes.size) as? PlaceReading.Bytes)?.bytes.contentEquals(bytes)
                } ?: false
            if (!isThere) onDisk { DocumentsContract.deleteDocument(resolver, place) }
            isThere
        }

    /** @param limit how many bytes are taken at most, because a chosen file can be anything, a film too. */
    suspend fun read(
        place: Uri,
        limit: Int,
    ): PlaceReading = withContext(Dispatchers.IO) { onDisk { readUpTo(place, limit) } ?: PlaceReading.Failed }

    /**
     * With "t", because plain writing may leave the end of a longer file behind a shorter one (M3b plan, F9). An app
     * that doesn't know "t" may still write.
     */
    private fun open(place: Uri): OutputStream =
        onDisk { resolver.openOutputStream(place, "wt") }
            ?: resolver.openOutputStream(place, "w")
            ?: throw IOException("nothing to write to")

    private fun readUpTo(
        place: Uri,
        limit: Int,
    ): PlaceReading {
        val stream = resolver.openInputStream(place) ?: throw IOException("nothing to read from")
        val taken = ByteArrayOutputStream()
        val piece = ByteArray(PIECE)
        stream.use {
            while (taken.size() <= limit) {
                val count = it.read(piece)
                if (count < 0) return PlaceReading.Bytes(taken.toByteArray())
                taken.write(piece, 0, count)
            }
        }
        return PlaceReading.TooMuch
    }

    private companion object {
        const val PIECE = 64 * 1024

        fun OutputStream.writeWhile(
            bytes: ByteArray,
            goOn: () -> Boolean,
        ) {
            for (start in bytes.indices step PIECE) {
                if (!goOn()) return
                write(bytes, start, minOf(PIECE, bytes.size - start))
            }
        }
    }
}

/**
 * Null when [block] failed. A place the reader chose can belong to any app, a cloud storage say, whose errors arrive
 * here as all kinds of RuntimeException. None of them is a reason to stop.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal fun <T : Any> onDisk(block: () -> T?): T? =
    try {
        block()
    } catch (e: IOException) {
        null
    } catch (e: RuntimeException) {
        null
    }
