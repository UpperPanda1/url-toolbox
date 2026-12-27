package io.github.upperpanda1.urltoolbox.feature.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import java.time.LocalDate

/** Android's own windows for files. */
class FileWindows(
    /** Asks where a new file goes. */
    val choosePlace: () -> Unit,
    val chooseFile: () -> Unit,
)

/**
 * [FileWindows] that answer to [onEvent]. Belongs to the screen and not to a dialog, so that the answer also arrives
 * when Android ended the app while its window was open.
 */
@Composable
fun rememberFileWindows(onEvent: (TransferEvent) -> Unit): FileWindows {
    // Closing the window is an answer, too: nothing to say about it.
    val newFile =
        rememberLauncherForActivityResult(CreateDocument("application/json")) { place ->
            place?.let { onEvent(TransferEvent.PlaceChosen(it)) }
        }
    val file =
        rememberLauncherForActivityResult(OpenDocument()) { place ->
            place?.let { onEvent(TransferEvent.FileChosen(it)) }
        }
    return FileWindows(
        choosePlace = { newFile.open("url-toolbox-${LocalDate.now()}.json", onEvent) },
        // Every file, because older Android versions don't know what a .json is (M3b plan, F15).
        chooseFile = { file.open(arrayOf("*/*"), onEvent) },
    )
}

private fun <I> ActivityResultLauncher<I>.open(
    input: I,
    onEvent: (TransferEvent) -> Unit,
) = try {
    launch(input)
} catch (_: ActivityNotFoundException) {
    onEvent(TransferEvent.NoApp)
}
