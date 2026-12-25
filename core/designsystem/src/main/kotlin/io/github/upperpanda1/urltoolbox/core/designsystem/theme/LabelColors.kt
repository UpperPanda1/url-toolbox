package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * The colours a person can give what they saved (ui-build-plan.md §9.5), the same in light and dark. Red, yellow and
 * green are left out: they mean danger, careful and okay here. The five differ in lightness as well as in hue, so that
 * people who see red and green alike can tell them apart.
 */
object LabelColors {
    val pink = Color(0xFFEE4E9B)
    val purple = Color(0xFFA879E3)
    val blue = Color(0xFFB1D0FE)
    val teal = Color(0xFF3FA3B5)
    val brown = Color(0xFFCDA674)

    /** Icons drawn on any of them; the ink of the verdict colours. */
    val onLabel = Color(0xFF1A0E20)
}
