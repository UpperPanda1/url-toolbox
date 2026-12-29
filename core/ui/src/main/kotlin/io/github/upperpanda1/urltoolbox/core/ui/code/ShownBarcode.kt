package io.github.upperpanda1.urltoolbox.core.ui.code

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.qr.Barcode
import io.github.upperpanda1.urltoolbox.core.qr.BarcodePainter
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.R

/**
 * The word under a result that shows a scanned barcode again, for a till or a gate (ui-build-plan.md §15).
 *
 * @param registrableDomain when it holds a link, the part of it that counts.
 */
@Composable
internal fun ShowBarcode(
    code: Barcode,
    payload: Payload,
    registrableDomain: String?,
) {
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    QuietAction(stringResource(R.string.result_show_barcode)) { fullScreen = true }
    if (fullScreen) FullScreenBarcode(code, payload, registrableDomain) { fullScreen = false }
}

@Composable
internal fun FullScreenBarcode(
    code: Barcode,
    payload: Payload,
    registrableDomain: String?,
    onClose: () -> Unit,
) = FullScreen(onClose, about = { CodeCaption(payload, registrableDomain) }) { width, height ->
    BarcodePixels(code, width, height, stringResource(R.string.barcode_description, payload.caption()))
}

/** As large as whole pixels allow, and a sentence instead where even the smallest would be cut off. */
@Composable
private fun BarcodePixels(
    code: Barcode,
    width: Dp,
    height: Dp,
    description: String,
) {
    val density = LocalDensity.current
    val picture =
        remember(code, width, height, density) {
            with(density) { BarcodePainter.paint(code, width.roundToPx(), height.roundToPx(), THINNEST.roundToPx()) }
                ?.let { Bitmap.createBitmap(it.argb, it.width, it.height, Bitmap.Config.ARGB_8888).asImageBitmap() }
        }
    if (picture == null) {
        Text(
            stringResource(R.string.barcode_no_room),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(Spacing.xl),
        )
        return
    }
    val size = with(density) { Modifier.size(picture.width.toDp(), picture.height.toDp()) }
    Canvas(size.semantics { contentDescription = description }) { drawInTheMiddle(picture) }
}

/** A bar thinner than this, a sixth of a millimetre, is hard for a till to read. */
private val THINNEST = 1.dp
