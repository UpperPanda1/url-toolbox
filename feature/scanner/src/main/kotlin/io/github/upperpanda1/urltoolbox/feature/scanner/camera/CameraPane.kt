package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import android.content.Context
import android.os.SystemClock
import android.util.Size
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfoUnavailableException
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.InitializationException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.upperpanda1.urltoolbox.core.barcode.DecoderSettings
import io.github.upperpanda1.urltoolbox.core.barcode.ZxingCppDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * The live camera. It runs exactly as long as this is on screen and the app is in front: leaving the composition
 * releases it, and CameraX stops it with the activity. Needs the camera permission.
 *
 * @param viewfinder where the frame is on screen.
 * @param onResult called on the main thread for every frame that was read.
 * @param onFailure the camera can't be used: another app has it, or Android refuses.
 */
@Composable
fun CameraPane(
    viewfinder: Viewfinder,
    controls: CameraControls,
    onResult: (FrameResult) -> Unit,
    onFailure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val currentViewfinder by rememberUpdatedState(viewfinder)
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnFailure by rememberUpdatedState(onFailure)
    var surface by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(context, owner) {
        try {
            runCamera(
                context = context.applicationContext,
                owner = owner,
                controls = controls,
                screen =
                    CameraScreen(
                        viewfinder = { currentViewfinder },
                        onSurface = { surface = it },
                        onResult = { currentOnResult(it) },
                        onFailure = { currentOnFailure() },
                    ),
            )
        } catch (_: InitializationException) {
            currentOnFailure()
        } catch (_: CameraInfoUnavailableException) {
            currentOnFailure()
        } catch (_: IllegalArgumentException) {
            // No camera fits, although the device says that it has one.
            currentOnFailure()
        }
    }
    surface?.let { request ->
        CameraXViewfinder(
            surfaceRequest = request,
            modifier = modifier,
            isTapToFocusEnabled = true,
            isPinchToZoomEnabled = true,
            onZoomRatioChanged = controls::pinched,
        )
    }
}

/** What a running camera needs from the screen, and tells it. */
private class CameraScreen(
    val viewfinder: () -> Viewfinder,
    val onSurface: (SurfaceRequest?) -> Unit,
    val onResult: (FrameResult) -> Unit,
    val onFailure: () -> Unit,
)

/** Runs the camera until the calling coroutine is cancelled, then lets go of it. CameraX insists on the main thread. */
private suspend fun runCamera(
    context: Context,
    owner: LifecycleOwner,
    controls: CameraControls,
    screen: CameraScreen,
): Unit =
    withContext(Dispatchers.Main.immediate) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val selector = provider.bestCamera()
        val main = ContextCompat.getMainExecutor(context)
        val reading = Executors.newSingleThreadExecutor()
        val preview = Preview.Builder().setResolutionSelector(PREVIEW_SIZE).build()
        val analysis = ImageAnalysis.Builder().setResolutionSelector(READING_SIZE).build()
        try {
            preview.setSurfaceProvider { screen.onSurface(it) }
            val job = coroutineContext.job
            // A frame read just as the reader left the screen is dropped, or its result would open over another tab.
            val report = { result: FrameResult -> main.execute { if (job.isActive) screen.onResult(result) } }
            val decoder = ZxingCppDecoder(DecoderSettings.CAMERA)
            analysis.setAnalyzer(
                reading,
                CodeAnalyzer(decoder, screen.viewfinder, SystemClock::elapsedRealtime, report),
            )
            val camera = provider.bindToLifecycle(owner, selector, preview, analysis)
            val hardware = camera.asHardware()
            controls.started(hardware)
            camera.cameraInfo.cameraState.observe(owner) { state ->
                if (state.isLost()) screen.onFailure()
                // Also after the app was in the background, where the camera forgot its light and zoom (M2b plan, F4).
                if (state.type == CameraState.Type.OPEN) controls.started(hardware)
            }
            try {
                awaitCancellation()
            } finally {
                camera.cameraInfo.cameraState.removeObservers(owner)
            }
        } finally {
            analysis.clearAnalyzer()
            provider.unbind(preview, analysis)
            controls.stopped()
            screen.onSurface(null)
            // Lets a frame that is being read finish, then ends the thread.
            reading.shutdown()
        }
    }

/** The back camera, or the one there is: a laptop or a tablet stand may only have one facing the person. */
private fun ProcessCameraProvider.bestCamera(): CameraSelector =
    listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA).firstOrNull { hasCamera(it) }
        ?: CameraSelector.Builder().build()

/** CameraX tries again by itself after a brief hiccup; every other error lasts until something changes. */
private fun CameraState.isLost(): Boolean = error != null && error?.code != CameraState.ERROR_OTHER_RECOVERABLE_ERROR

private fun Camera.asHardware() =
    object : CameraHardware {
        override val hasLight get() = cameraInfo.hasFlashUnit()
        override val maxZoom get() = cameraInfo.zoomState.value?.maxZoomRatio ?: 1f

        override fun setLight(on: Boolean) {
            cameraControl.enableTorch(on)
        }

        override fun setZoom(ratio: Float) {
            cameraControl.setZoomRatio(ratio)
        }
    }

/** Both see the same picture: 4:3 is what sensors have, so neither is cut (M2b plan, decisions). */
private val SAME_SHAPE = AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)
private val PREVIEW_SIZE = ResolutionSelector.Builder().setAspectRatioStrategy(SAME_SHAPE).build()

/** Enough for a dense code at arm's length; the default, 640 x 480, isn't, and more costs time and battery. */
private val READING_SIZE =
    ResolutionSelector
        .Builder()
        .setAspectRatioStrategy(SAME_SHAPE)
        .setResolutionStrategy(
            ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
        ).build()
