package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Colours over the camera picture. Fixed, because the picture under them is neither light nor dark. */
object CameraColors {
    /** Behind the camera while it is starting or off. */
    val backdrop = Color(0xFF1B181C)

    /** Dims what is outside the frame; [onShade] on it is at least 4.5:1 even over a white wall. */
    val shade = Color(0x99000000)
    val onShade = Color.White
}
