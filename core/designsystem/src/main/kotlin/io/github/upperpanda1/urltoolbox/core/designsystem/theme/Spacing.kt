package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.unit.dp

/** Spacing on a 4 dp grid, the same as the pixel step (ui-build-plan.md §2.3). */
object Spacing {
    val none = 0.dp

    /** Icon to its label inside a chip. */
    val xs = 4.dp

    /** Between chips; inside compact rows. */
    val s = 8.dp

    /** Field to field. */
    val m = 12.dp

    /** Screen edge on phones; card padding. */
    val l = 16.dp

    /** Screen edge at 600 dp and wider; section to section. */
    val xl = 24.dp

    /** Above an empty-state illustration. */
    val xxl = 32.dp
}
