package io.github.upperpanda1.urltoolbox.core.ui.picture

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.qr.QrPainter
import io.github.upperpanda1.urltoolbox.core.qr.QrPicture
import io.github.upperpanda1.urltoolbox.core.ui.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** What the buttons under a QR code do with its picture. */
class PictureActions(
    /** Android's share sheet, with a preview of that title. */
    val share: (text: String, look: QrLook, title: String) -> Unit,
    /** Android's own window for choosing where a new file goes. */
    val save: (text: String, look: QrLook) -> Unit,
)

/** [PictureActions] that report on [snackbar]. */
@Composable
fun rememberPictureActions(snackbar: SnackbarHostState): PictureActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files = remember(context) { PictureFiles(context) }
    val saved = stringResource(R.string.code_picture_saved)
    val notSaved = stringResource(R.string.code_picture_failed)
    val notShared = stringResource(R.string.code_share_failed)
    val noApp = stringResource(R.string.result_no_app)

    // Android may end the app while the reader chooses a place, so what to write is kept, not the picture itself.
    var text by rememberSaveable { mutableStateOf<String?>(null) }
    var look by rememberSaveable { mutableStateOf(QrLook.CLASSIC) }
    var sharing by remember { mutableStateOf<Job?>(null) }
    val choosePlace =
        rememberLauncherForActivityResult(CreateDocument(PictureFiles.PNG)) { place: Uri? ->
            val chosen = text
            text = null
            // Closing the window is an answer, too: nothing to say about it.
            if (place == null || chosen == null) return@rememberLauncherForActivityResult
            scope.launch {
                val done = onDisk { files.write(pictureOf(chosen, look), place) } != null
                snackbar.showSnackbar(if (done) saved else notSaved)
            }
        }
    return PictureActions(
        share = { shared, inLook, title ->
            // A second tap while the first one is still at work would open two sheets.
            if (sharing?.isActive != true) {
                sharing =
                    scope.launch {
                        val picture = onDisk { files.shareable(pictureOf(shared, inLook)) }
                        if (picture == null) {
                            // On its own: another try mustn't wait until the message has gone.
                            scope.launch { snackbar.showSnackbar(notShared) }
                        } else {
                            context.startActivity(files.shareIntent(picture, title))
                        }
                    }
            }
        },
        save = { toSave, inLook ->
            text = toSave
            look = inLook
            try {
                choosePlace.launch(FILE_NAME)
            } catch (_: ActivityNotFoundException) {
                text = null
                scope.launch { snackbar.showSnackbar(noApp) }
            }
        },
    )
}

/** Big enough to print: whole pixels, at least [MIN_SIDE] wide. */
private fun pictureOf(
    text: String,
    look: QrLook,
): QrPicture {
    val code = QrEncoder.encode(text) ?: throw IOException("no code for this text")
    return QrPainter.paint(code, look, QrPainter.squareToFill(code, MIN_SIDE))
}

/**
 * Runs [block] off the main thread; null when it failed. The place the reader chose can belong to any app, a cloud
 * storage say, whose errors arrive here as all kinds of RuntimeException. None of them is a reason to stop.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
private suspend fun <T : Any> onDisk(block: () -> T): T? =
    withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: IOException) {
            null
        } catch (e: RuntimeException) {
            null
        }
    }

private const val FILE_NAME = "qr-code.png"
private const val MIN_SIDE = 1024
