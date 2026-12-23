package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The parts of a running camera that the buttons use, so they can be tested without one. */
interface CameraHardware {
    val hasLight: Boolean
    val maxZoom: Float

    fun setLight(on: Boolean)

    fun setZoom(ratio: Float)
}

/**
 * The light and zoom buttons' state. The camera forgets both when it stops (M2b plan, F4), so every start begins
 * with the light off and no zoom, and the buttons say so.
 */
@Stable
class CameraControls {
    var hasLight by mutableStateOf(false)
        private set
    var canZoom by mutableStateOf(false)
        private set
    var lightOn by mutableStateOf(false)
        private set
    var zoom by mutableFloatStateOf(1f)
        private set
    private var hardware: CameraHardware? = null

    fun started(camera: CameraHardware) {
        hardware = camera
        hasLight = camera.hasLight
        canZoom = camera.maxZoom >= CLOSER
        lightOn = false
        zoom = 1f
    }

    fun stopped() {
        hardware = null
        hasLight = false
        canZoom = false
        lightOn = false
        zoom = 1f
    }

    fun toggleLight() {
        val camera = hardware?.takeIf { it.hasLight } ?: return
        lightOn = !lightOn
        camera.setLight(lightOn)
    }

    /** 1x to 2x and back; from any pinched value, back to 1x. */
    fun toggleZoom() {
        val camera = hardware ?: return
        zoom = if (zoom == 1f && canZoom) CLOSER else 1f
        camera.setZoom(zoom)
    }

    /** The reader pinched; the camera has already zoomed. */
    fun pinched(ratio: Float) {
        zoom = ratio
    }

    private companion object {
        const val CLOSER = 2f
    }
}
