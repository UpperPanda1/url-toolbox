package io.github.upperpanda1.urltoolbox.core.ui.code

import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.ui.R
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.minutes

/**
 * A code for someone standing next to you to scan (ui-build-plan.md §7.6): white from edge to edge, at full brightness.
 * The brightness belongs to this window alone, so closing it brings back the reader's own. The screen stays on for
 * [AWAKE], and after that goes off as usual: a phone that is put down with a code on it must not stay lit.
 */
@Composable
internal fun FullScreenCode(
    made: MadeCode,
    look: QrLook,
    onClose: () -> Unit,
) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.shine() }
    var awake by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(AWAKE)
        awake = false
    }
    // Always light: what is written here stands on white.
    UrlToolboxTheme(darkTheme = false, dynamicColor = false) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.White)
                .then(if (awake) Modifier.keepScreenOn() else Modifier)
                .testTag("code_full_screen")
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            // Beside the code when there is room, else below it, with the code smaller if need be: the way out must
            // be in sight.
            val height = maxHeight
            if (maxWidth - height >= ROOM) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CodeAsLargeAs(height, made, look)
                    AboutAndClose(made, onClose, Modifier.weight(1f))
                }
            } else {
                val side = minOf(maxWidth, maxOf(height - ROOM, height / 2))
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CodeAsLargeAs(side, made, look)
                    AboutAndClose(made, onClose, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun CodeAsLargeAs(
    side: Dp,
    made: MadeCode,
    look: QrLook,
) {
    val description = stringResource(R.string.code_description, made.payload.caption())
    QrPixels(made.code, look, side, Modifier.semantics { contentDescription = description })
}

@Composable
private fun AboutAndClose(
    made: MadeCode,
    onClose: () -> Unit,
    modifier: Modifier,
) = Column(
    modifier.padding(horizontal = Spacing.xl, vertical = Spacing.l),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    CodeCaption(made.payload, made.registrableDomain)
    PixelButton(onClick = onClose) { Text(stringResource(R.string.code_close)) }
}

private fun Window.shine() {
    if (attributes.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL) {
        attributes = attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
    }
    // Dark icons on white: the clock and battery, and Android's own three buttons.
    WindowCompat.getInsetsController(this, decorView).run {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }
}

private val AWAKE = 2.minutes

/** What the caption and Close take, below the code or beside it. */
private val ROOM = 200.dp
