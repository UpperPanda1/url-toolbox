package io.github.upperpanda1.urltoolbox.feature.scanner

import android.net.Uri
import io.github.upperpanda1.urltoolbox.core.data.ScanOutcome
import io.github.upperpanda1.urltoolbox.core.data.ScannedCode
import io.github.upperpanda1.urltoolbox.core.payload.Payload

/**
 * What the Scan screen shows (ui-build-plan.md §5.3, §5.4).
 *
 * @property found a code was just read: the frame snaps shut while its result is prepared.
 * @property sameCodeInView the code in front of the camera is the one that was just closed.
 */
data class ScanUiState(
    val sheet: ScanSheet? = null,
    val found: Boolean = false,
    val sameCodeInView: Boolean = false,
    val readingPicture: Boolean = false,
    val message: ScanMessage? = null,
)

sealed interface ScanSheet {
    /** A picture held several codes. */
    data class Choice(
        val codes: List<PictureCode>,
    ) : ScanSheet

    /** @property others the list this code was picked from, to go back to. */
    data class Result(
        val code: ScannedCode,
        val outcome: ScanOutcome,
        val others: Choice? = null,
    ) : ScanSheet
}

data class PictureCode(
    val code: ScannedCode,
    val payload: Payload,
)

enum class ScanMessage { NoCodeInPicture, PictureUnreadable, NoPictureApp }

sealed interface ScanEvent {
    data class PicturePicked(
        val picture: Uri,
    ) : ScanEvent

    /** The phone has no app to pick a picture with. */
    data object NoPictureApp : ScanEvent

    data class CodePicked(
        val code: PictureCode,
    ) : ScanEvent

    /** The frame's animation is over, so the result may show. */
    data object SnapFinished : ScanEvent

    data object Save : ScanEvent

    data object ShowOthers : ScanEvent

    data object SheetClosed : ScanEvent

    data object MessageShown : ScanEvent
}
