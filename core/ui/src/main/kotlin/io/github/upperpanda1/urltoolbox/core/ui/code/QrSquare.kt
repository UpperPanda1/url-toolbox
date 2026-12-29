package io.github.upperpanda1.urltoolbox.core.ui.code

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.pixelOutline
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.qr.QrCode
import io.github.upperpanda1.urltoolbox.core.qr.QrPainter
import io.github.upperpanda1.urltoolbox.core.ui.R

/**
 * A code on its card (ui-build-plan.md §7.3). White in dark mode, too: scanners need dark on light, and the empty rim.
 *
 * @param caption what the code holds, for TalkBack.
 * @param onOpen a tap opens it full screen.
 */
@Composable
internal fun QrSquare(
    code: QrCode,
    look: QrLook,
    caption: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = SteppedCornerShape()
    val description = stringResource(R.string.code_description, caption)
    Box(
        modifier
            .size(SIDE)
            .clip(shape)
            .background(Color.White)
            .clickable(onClickLabel = stringResource(R.string.code_full_screen), role = Role.Button, onClick = onOpen)
            .border(OUTLINE, MaterialTheme.pixelOutline, shape)
            .padding(OUTLINE)
            .semantics { contentDescription = description },
    ) { QrPixels(code, look, SIDE - OUTLINE * 2) }
}

/** The code as large as whole pixels allow in a square of [side], in its middle. Never scaled, so it never blurs. */
@Composable
internal fun QrPixels(
    code: QrCode,
    look: QrLook,
    side: Dp,
    modifier: Modifier = Modifier,
) {
    val room = with(LocalDensity.current) { side.roundToPx() }
    val picture =
        remember(code, look, room) {
            val pixels = QrPainter.paint(code, look, QrPainter.squareToFit(code, room))
            Bitmap.createBitmap(pixels.argb, pixels.side, pixels.side, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    Canvas(modifier.size(side)) { drawInTheMiddle(picture) }
}

/** Pixel for pixel. */
internal fun DrawScope.drawInTheMiddle(picture: ImageBitmap) {
    val size = IntSize(picture.width, picture.height)
    val left = (this.size.width.toInt() - size.width) / 2
    val top = (this.size.height.toInt() - size.height) / 2
    drawImage(picture, dstOffset = IntOffset(left, top), dstSize = size, filterQuality = FilterQuality.None)
}

private val SIDE = 232.dp
private val OUTLINE = 2.dp
