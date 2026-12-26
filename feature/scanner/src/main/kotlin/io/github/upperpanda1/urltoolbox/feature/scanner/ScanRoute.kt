package io.github.upperpanda1.urltoolbox.feature.scanner

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.CameraControls
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.CameraPane

/**
 * The Scan tab, wired to its ViewModel, the camera, Android's permission question and the photo picker.
 *
 * @param organise the card for label, folder and tags of a saved item; it belongs to the Library.
 */
@Composable
fun ScanRoute(
    onOpenSettings: () -> Unit,
    navigation: ResultNavigation,
    organise: @Composable (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val permission = rememberCameraPermission()
    var failed by remember { mutableStateOf(false) }
    val picker =
        rememberLauncherForActivityResult(PickVisualMedia()) { picture ->
            if (picture != null) viewModel.onEvent(ScanEvent.PicturePicked(picture))
        }
    // The other app that had the camera may be done with it.
    LifecycleResumeEffect(Unit) {
        failed = false
        onPauseOrDispose {}
    }
    val pickPicture = { picker.pickPicture(viewModel::onEvent) }
    ScanScreen(
        state = state,
        view = scanView(permission.access, failed),
        actions =
            ScanActions(
                allowCamera = permission.ask,
                openSettings = onOpenSettings,
                retryCamera = { failed = false },
                pickPicture = pickPicture,
                openAppSettings = permission.openSettings,
            ),
        navigation = navigation,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        organise = organise,
    ) {
        LiveCamera(state, viewModel, onFailure = { failed = true }, pickPicture)
    }
}

internal fun ActivityResultLauncher<PickVisualMediaRequest>.pickPicture(onEvent: (ScanEvent) -> Unit) =
    try {
        launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    } catch (_: ActivityNotFoundException) {
        onEvent(ScanEvent.NoPictureApp)
    }

internal fun scanView(
    access: CameraAccess,
    failed: Boolean,
): ScanView =
    when (access) {
        CameraAccess.Ready -> if (failed) ScanView.Unavailable else ScanView.Camera
        CameraAccess.Ask -> ScanView.Ask
        CameraAccess.Off -> ScanView.Off
        CameraAccess.Missing -> ScanView.Missing
    }

@Composable
private fun LiveCamera(
    state: ScanUiState,
    viewModel: ScanViewModel,
    onFailure: () -> Unit,
    onPickPicture: () -> Unit,
) {
    val controls = remember { CameraControls() }
    val snap = rememberSnap(state.found) { viewModel.onEvent(ScanEvent.SnapFinished) }
    val debuggable = LocalContext.current.isDebuggable()
    var readMs by remember { mutableLongStateOf(0) }
    CameraView(
        controls,
        state.sameCodeInView,
        snap,
        onPickPicture,
        readMs.takeIf { debuggable },
    ) { viewfinder, modifier ->
        CameraPane(
            viewfinder = viewfinder,
            controls = controls,
            onResult = {
                if (debuggable) readMs = it.readMs
                viewModel.onFrame(it.code, it.at)
            },
            onFailure = onFailure,
            modifier = modifier,
        )
    }
}

/**
 * The signature moment (ui-ux.md §3.5): a tick, and the frame snaps shut. With animations turned off, Compose jumps to
 * the end, so the result shows at once.
 */
@Composable
internal fun rememberSnap(
    found: Boolean,
    onFinished: () -> Unit,
): () -> Float {
    val haptics = LocalHapticFeedback.current
    val snap = remember { Animatable(0f) }
    LaunchedEffect(found) {
        if (found) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            snap.animateTo(1f, tween(SNAP_MS, easing = LinearEasing))
            onFinished()
        } else {
            snap.snapTo(0f)
        }
    }
    return { snap.value }
}

internal class CameraPermission(
    val access: CameraAccess,
    val ask: () -> Unit,
    val openSettings: () -> Unit,
)

@Composable
internal fun rememberCameraPermission(): CameraPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var granted by remember { mutableStateOf(context.mayUseCamera()) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val mayExplain = { activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true }
    // Kept as state: after a second no it is the only thing that changes, and the screen must follow it.
    var canExplain by remember { mutableStateOf(mayExplain()) }
    val request =
        rememberLauncherForActivityResult(RequestPermission()) { yes ->
            granted = yes
            refused = !yes
            canExplain = mayExplain()
        }
    // The reader may have changed it in Android's settings meanwhile.
    LifecycleResumeEffect(Unit) {
        granted = context.mayUseCamera()
        canExplain = mayExplain()
        onPauseOrDispose {}
    }
    return CameraPermission(
        access = cameraAccess(hasCamera, granted, refused, canExplain),
        ask = { request.launch(Manifest.permission.CAMERA) },
        openSettings = {
            // "Ask every time" may be chosen there, so afterwards asking is worth another try.
            refused = false
            context.openAppSettings()
        },
    )
}

private fun Context.mayUseCamera() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

private fun Context.isDebuggable() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

private const val SNAP_MS = 250
