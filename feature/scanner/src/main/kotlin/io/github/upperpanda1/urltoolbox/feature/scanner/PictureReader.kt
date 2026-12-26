package io.github.upperpanda1.urltoolbox.feature.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.upperpanda1.urltoolbox.core.barcode.BarcodeDecoder
import io.github.upperpanda1.urltoolbox.core.barcode.DecodedBarcode
import io.github.upperpanda1.urltoolbox.core.barcode.DecoderSettings
import io.github.upperpanda1.urltoolbox.core.barcode.ZxingCppDecoder
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Finds the codes in a picture the person picked. */
fun interface PictureReader {
    /** Null when the picture can't be opened; empty when it holds no code. */
    suspend fun read(picture: Uri): List<DecodedBarcode>?
}

/**
 * Reads a smaller version first, which is quick and finds nearly every code, and only looks at a bigger one when
 * that finds none. A whole camera photo is never held in memory (03-requirements.md AN-8).
 */
class ContentPictureReader internal constructor(
    private val open: (Uri) -> java.io.InputStream?,
    private val decoder: BarcodeDecoder,
    private val dispatcher: CoroutineDispatcher,
) : PictureReader {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ) : this({ context.contentResolver.openInputStream(it) }, ZxingCppDecoder(DecoderSettings.IMAGE), dispatcher)

    /** The picture comes from another app, whose own mistakes arrive here as any kind of RuntimeException. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun read(picture: Uri): List<DecodedBarcode>? =
        withContext(dispatcher) {
            try {
                readSizes(picture)
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                // Also when the permission to read it, which was only lent, is gone.
                null
            }
        }

    private fun readSizes(picture: Uri): List<DecodedBarcode>? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(picture)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        // Lazy, so the bigger size is only loaded when the smaller one held nothing.
        val readings =
            PIXEL_LIMITS
                .asSequence()
                .map { reduction(bounds.outWidth, bounds.outHeight, it) }
                .distinct()
                .mapNotNull { load(picture, it) }
                .map(::codesIn)
        var last: List<DecodedBarcode>? = null
        return readings.onEach { last = it }.firstOrNull { it.isNotEmpty() } ?: last
    }

    private fun codesIn(bitmap: Bitmap): List<DecodedBarcode> =
        try {
            decoder.decode(bitmap)
        } finally {
            bitmap.recycle()
        }

    private fun load(
        picture: Uri,
        reduction: Int,
    ): Bitmap? {
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = reduction
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        return try {
            open(picture)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: OutOfMemoryError) {
            // A small phone with a big picture: the smaller version has been read already.
            null
        }
    }

    private companion object {
        /** About 16 and 48 MB of memory. */
        val PIXEL_LIMITS = listOf(4_000_000L, 12_500_000L)
    }
}

/** The smallest power of two that brings a picture under [limit] pixels when both sides are divided by it. */
internal fun reduction(
    width: Int,
    height: Int,
    limit: Long,
): Int {
    var by = 1
    while (width.toLong() / by * (height / by) > limit) by *= 2
    return by
}
