package io.github.upperpanda1.urltoolbox.feature.scanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.CodeIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.CameraColors
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.CameraControls
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.Viewfinder
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The camera with its frame, hint and buttons (ui-build-plan.md §5.3).
 *
 * @param snap how far the frame has snapped shut, 0 to 1.
 * @param readMs how long reading a frame takes, shown in debug builds only; null hides it.
 * @param camera the picture itself, told where the frame is.
 */
@Composable
internal fun CameraView(
    controls: CameraControls,
    sameCodeInView: Boolean,
    snap: () -> Float,
    onPickPicture: () -> Unit,
    readMs: Long? = null,
    camera: @Composable (Viewfinder, Modifier) -> Unit,
) {
    val description = stringResource(R.string.scan_camera_view)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val frame = frameSize(maxWidth, maxHeight)
        val sideways = maxWidth > maxHeight
        camera(
            Viewfinder(maxWidth.value, maxHeight.value, frame.value),
            Modifier.fillMaxSize().semantics { contentDescription = description },
        )
        ViewfinderOverlay(frame, snap, Modifier.fillMaxSize())
        // Under the frame, unless that is where the buttons are.
        val below = (maxHeight + frame) / 2 + Spacing.l
        if (sideways || maxHeight - below > ROOM_FOR_HINT_AND_BUTTONS) Hint(sameCodeInView, Modifier.offset(y = below))
        Buttons(
            controls,
            onPickPicture,
            sideways,
            Modifier
                .align(if (sideways) Alignment.CenterEnd else Alignment.BottomCenter)
                .padding(Spacing.l),
        )
        readMs?.let { Text("$it ms", color = CameraColors.onShade, modifier = Modifier.padding(Spacing.s)) }
    }
}

/** 65 % of the shorter side: big enough to aim at easily, with room for the buttons. */
internal fun frameSize(
    width: Dp,
    height: Dp,
): Dp = (min(width, height) * FRAME_SHARE).coerceAtMost(MAX_FRAME)

@Composable
private fun Hint(
    sameCodeInView: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        stringResource(if (sameCodeInView) R.string.scan_hint_same_code else R.string.scan_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = CameraColors.onShade,
        textAlign = TextAlign.Center,
        modifier =
            modifier.fillMaxWidth().padding(horizontal = Spacing.l).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Buttons(
    controls: CameraControls,
    onPickPicture: () -> Unit,
    sideways: Boolean,
    modifier: Modifier = Modifier,
) {
    val buttons = @Composable {
        if (controls.hasLight) LightButton(controls)
        PixelButton(onClick = onPickPicture) { Text(stringResource(R.string.scan_picture)) }
        if (controls.canZoom) ZoomButton(controls)
    }
    if (sideways) {
        Column(modifier, Arrangement.spacedBy(Spacing.s), Alignment.CenterHorizontally) { buttons() }
    } else {
        // Wraps when the reader's font is large.
        FlowRow(
            modifier,
            Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
            Arrangement.spacedBy(Spacing.xs),
        ) { buttons() }
    }
}

@Composable
private fun LightButton(controls: CameraControls) {
    val state = stringResource(if (controls.lightOn) R.string.scan_on else R.string.scan_off)
    PixelButton(
        onClick = controls::toggleLight,
        style = if (controls.lightOn) PixelButtonStyle.Tonal else PixelButtonStyle.Outlined,
        modifier = Modifier.semantics { stateDescription = state },
    ) { Icon(CodeIcons.Light, contentDescription = stringResource(R.string.scan_light)) }
}

@Composable
private fun ZoomButton(controls: CameraControls) {
    val zoom = controls.zoom.asZoom()
    val description = stringResource(R.string.scan_zoom, zoom)
    PixelButton(onClick = controls::toggleZoom) {
        Text("$zoom\u00D7", maxLines = 1, modifier = Modifier.semantics { contentDescription = description })
    }
}

/** "1", "2" or "1.4": one digit after the point, and none when it is zero. */
internal fun Float.asZoom(): String {
    val tenths = (this * TENTHS).roundToInt()
    return if (tenths % TENTHS == 0) "${tenths / TENTHS}" else String.format(Locale.getDefault(), "%.1f", this)
}

private const val TENTHS = 10
private const val FRAME_SHARE = 0.65f
private val MAX_FRAME = 320.dp
private val ROOM_FOR_HINT_AND_BUTTONS = 104.dp
