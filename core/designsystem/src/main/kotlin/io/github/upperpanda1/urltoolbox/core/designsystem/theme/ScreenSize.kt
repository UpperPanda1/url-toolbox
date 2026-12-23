package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.unit.dp

/** Sizes every screen shares (ui-build-plan.md §6.9). */
object ScreenSize {
    /** From here on a window is wide: a rail instead of a bar, and [Spacing.xl] at the edges. */
    val wide = 600.dp

    /** Text and buttons stay in a column no wider than this. */
    val maxColumn = 640.dp

    /** The least height of anything to tap. */
    val touchTarget = 48.dp
}
