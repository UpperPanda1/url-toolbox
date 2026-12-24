package io.github.upperpanda1.urltoolbox.core.ui.picture

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.upperpanda1.urltoolbox.core.qr.QrPicture
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Lets another app read a shared picture. A class of our own, because Android's documentation warns that using
 * [FileProvider] itself crashes on some devices (M4a plan, F10).
 */
class PictureProvider : FileProvider()

/** Gets a QR code's picture out of the app, as a PNG. Everything here works on files: not for the main thread. */
internal class PictureFiles(
    private val context: Context,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /**
     * Puts [picture] where one other app can read it, under a new name each time: the app it was shared with before
     * may still be sending the last one. Pictures over an hour old go first, since they can hold a password; the
     * last ones stay in the cache, which no other app can read, until the next share or until Android clears it.
     *
     * @throws IOException when the phone can't store it.
     */
    fun shareable(picture: QrPicture): Uri {
        val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
        folder.listFiles()?.filter { it.lastModified() < now() - KEEP_MS }?.forEach { it.delete() }
        val file = File.createTempFile("qr-code-", ".png", folder)
        file.outputStream().use { picture.writePng(it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.pictures", file)
    }

    /** @throws IOException when [to] can't be written. */
    fun write(
        picture: QrPicture,
        to: Uri,
    ) {
        val stream = context.contentResolver.openOutputStream(to) ?: throw IOException("nothing to write to")
        stream.use { picture.writePng(it) }
    }

    /** Android's share sheet for a [picture] from [shareable], with a preview named [title]. */
    fun shareIntent(
        picture: Uri,
        title: String,
    ): Intent {
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(PNG)
                .putExtra(Intent.EXTRA_STREAM, picture)
                .putExtra(Intent.EXTRA_TITLE, title)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The share sheet takes its preview from here.
        send.clipData = ClipData.newUri(context.contentResolver, null, picture)
        return Intent.createChooser(send, null)
    }

    private fun QrPicture.writePng(to: OutputStream) {
        val bitmap = Bitmap.createBitmap(argb, side, side, Bitmap.Config.ARGB_8888)
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, LOSSLESS, to)) throw IOException("the picture wasn't written")
    }

    companion object {
        const val PNG = "image/png"
        private const val FOLDER = "shared"
        private const val KEEP_MS = 60 * 60 * 1000L
        private const val LOSSLESS = 100
    }
}
