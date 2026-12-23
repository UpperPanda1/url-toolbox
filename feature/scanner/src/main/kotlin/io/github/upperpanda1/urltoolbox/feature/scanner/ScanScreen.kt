package io.github.upperpanda1.urltoolbox.feature.scanner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.CameraColors
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation

/** What fills the space between the top bar and the tabs. */
enum class ScanView {
    Camera,

    /** The camera failed: another app has it, or Android refuses. */
    Unavailable,
    Ask,
    Off,
    Missing,
}

/** What the buttons of the Scan screen do besides [ScanEvent]s. */
class ScanActions(
    val allowCamera: () -> Unit,
    val openSettings: () -> Unit,
    val retryCamera: () -> Unit,
    val pickPicture: () -> Unit,
    val openAppSettings: () -> Unit,
)

/**
 * The Scan tab (ui-build-plan.md §5.3). The camera is a slot, so everything else can be tested without one. It is only
 * in the composition while it is needed: a result on show, another tab or Settings takes it out, and it stops.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    state: ScanUiState,
    view: ScanView,
    actions: ScanActions,
    navigation: ResultNavigation,
    onEvent: (ScanEvent) -> Unit,
    modifier: Modifier = Modifier,
    camera: @Composable () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    Messages(state.message, snackbar, onEvent)
    Scaffold(
        modifier = modifier.testTag("screen_Scan"),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scan_title), style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = actions.openSettings) {
                        Icon(PixelIcons.Settings, contentDescription = stringResource(R.string.scan_settings))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (view == ScanView.Camera) {
                Box(Modifier.fillMaxSize().background(CameraColors.backdrop)) { if (state.sheet == null) camera() }
            } else {
                Explanation(view, actions)
            }
            if (state.readingPicture) Reading()
        }
    }
    state.sheet?.let { ScanSheets(it, navigation, onEvent) }
}

@Composable
private fun Messages(
    message: ScanMessage?,
    snackbar: SnackbarHostState,
    onEvent: (ScanEvent) -> Unit,
) {
    val text =
        when (message) {
            ScanMessage.NoCodeInPicture -> stringResource(R.string.scan_no_code)
            ScanMessage.PictureUnreadable -> stringResource(R.string.scan_picture_unreadable)
            null -> return
        }
    LaunchedEffect(message) {
        snackbar.showSnackbar(text)
        onEvent(ScanEvent.MessageShown)
    }
}

/** Why there is no camera picture, and what works instead. */
@Composable
private fun Explanation(
    view: ScanView,
    actions: ScanActions,
) {
    val (title, hint) =
        when (view) {
            ScanView.Off -> R.string.scan_off_title to R.string.scan_off_hint
            ScanView.Missing -> R.string.scan_missing_title to R.string.scan_missing_hint
            ScanView.Unavailable -> R.string.scan_unavailable_title to R.string.scan_unavailable_hint
            else -> R.string.scan_ask_title to R.string.scan_ask_hint
        }
    LinkyMessage(
        title = stringResource(title),
        hint = stringResource(hint),
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.l),
    ) {
        when (view) {
            ScanView.Ask -> Button(R.string.scan_allow, PixelButtonStyle.Filled, actions.allowCamera)
            ScanView.Unavailable -> Button(R.string.scan_retry, PixelButtonStyle.Filled, actions.retryCamera)
            else -> Unit
        }
        // The first choice where the camera can't be had, the second where it can.
        val main = view == ScanView.Off || view == ScanView.Missing
        val style = if (main) PixelButtonStyle.Filled else PixelButtonStyle.Outlined
        Button(R.string.scan_picture, style, actions.pickPicture)
        if (view ==
            ScanView.Off
        ) {
            Button(R.string.scan_open_settings, PixelButtonStyle.Outlined, actions.openAppSettings)
        }
    }
}

@Composable
private fun Button(
    label: Int,
    style: PixelButtonStyle,
    onClick: () -> Unit,
) = PixelButton(onClick = onClick, style = style) { Text(stringResource(label)) }

@Composable
private fun BoxScope.Reading() {
    Surface(
        shape = SteppedCornerShape(steps = 1),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.align(Alignment.Center),
    ) {
        Text(
            stringResource(R.string.scan_reading),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(Spacing.l).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
