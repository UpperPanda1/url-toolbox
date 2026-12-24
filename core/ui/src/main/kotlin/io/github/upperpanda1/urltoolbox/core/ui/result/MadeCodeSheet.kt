package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.LinkWarning
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCodeAnswer
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.ui.present

/**
 * A QR code the person made, from the Library (ui-build-plan.md §7.7).
 *
 * @param inspection the offline check of [made], when it is one link.
 * @param actions from the screen below, with its [snackbar]: when Android ends the app while a place for the picture
 *   is being chosen, the sheet doesn't come back, but the screen does.
 */
@Composable
fun MadeCodeSheet(
    made: MadeCode,
    look: QrLook,
    inspection: UrlInspection?,
    actions: PictureActions,
    snackbar: SnackbarHostState,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit,
) = CodeSheet(onDismiss, snackbar) {
    SheetColumn {
        MadeCodeContent(made, look, inspection, actions)
        footer()
    }
}

/** The warning first, as before a link is opened or made into a code; then the code and what it says. */
@Composable
internal fun MadeCodeContent(
    made: MadeCode,
    look: QrLook,
    inspection: UrlInspection?,
    actions: PictureActions,
) {
    if (made.payload is Payload.Link && inspection?.url != null) LinkWarning(present(inspection), made.text)
    MadeCodeAnswer(made, look, actions, captioned = true)
}
