package io.github.upperpanda1.urltoolbox.core.ui.file

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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

/** What came of writing to a place. */
enum class Written {
    /** The place holds what was written, and nothing else. */
    CHECKED,

    /** It took everything, but gives back something else, or nothing: a cloud that is still busy, or a real loss. */
    UNSURE,
    FAILED,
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
     * Writes what [make] gives and reads it again. When that fails, or is cancelled half way, a new file is deleted if
     * its app allows that, so that nothing half done looks like a copy. A file that had something in it stays, whatever
     * is left of it: it is the reader's own.
     *
     * @param make null when there is nothing to write after all.
     */
    suspend fun writeChecked(
        place: Uri,
        make: suspend () -> ByteArray?,
    ): Written {
        var written = Written.FAILED
        var isNew = false
        try {
            // Asked to the end even when cancelled meanwhile, or nobody would know whether to tidy up. The answer is
            // kept in here, because a cancelled caller never gets what `withContext` returns.
            withContext(NonCancellable + Dispatchers.IO) {
                isNew = onDisk { readUpTo(place, limit = 0) { true } } is PlaceReading.Bytes
            }
            val bytes = make()
            if (bytes != null) written = withContext(Dispatchers.IO) { replace(place, bytes) { isActive } }
        } finally {
            if (written == Written.FAILED && isNew) {
                withContext(NonCancellable + Dispatchers.IO) {
                    onDisk { DocumentsContract.deleteDocument(resolver, place) }
                }
            }
        }
        return written
    }

    private fun replace(
        place: Uri,
        bytes: ByteArray,
        goOn: () -> Boolean,
    ): Written {
        onDisk { open(place).use { it.writeWhile(bytes, goOn) } } ?: return Written.FAILED
        if (!goOn()) return Written.FAILED
        val there = onDisk { readUpTo(place, bytes.size, goOn) as? PlaceReading.Bytes }
        return if (there?.bytes.contentEquals(bytes)) Written.CHECKED else Written.UNSURE
    }

    /** @param limit how many bytes are taken at most, because a chosen file can be anything, a film too. */
    suspend fun read(
        place: Uri,
        limit: Int,
    ): PlaceReading =
        withContext(Dispatchers.IO) {
            onDisk { readUpTo(place, limit) { isActive } }
                ?: PlaceReading.Failed
        }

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
        goOn: () -> Boolean,
    ): PlaceReading {
        val stream = resolver.openInputStream(place) ?: throw IOException("nothing to read from")
        val taken = ByteArrayOutputStream()
        val piece = ByteArray(PIECE)
        stream.use {
            while (taken.size() <= limit) {
                if (!goOn()) throw IOException("nobody waits for it any more")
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
