package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import org.junit.Test
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

class LabelColorsTest {
    private val labels =
        with(
            LabelColors,
        ) { listOf("pink" to pink, "purple" to purple, "blue" to blue, "teal" to teal, "brown" to brown) }

    /** Tiles without a label: the brand's light and dark ones, and two of a blue wallpaper. */
    private val plain =
        listOf(0xFFF5E4E7, 0xFF31282A, 0xFF272A2F, 0xFFE6E8EE).map { "plain ${it.toString(16)}" to Color(it) }

    @Test
    fun anIcon_isEasyToSeeOnEveryColour() {
        for ((_, colour) in labels) contrastRatio(LabelColors.onLabel, colour) shouldBeGreaterThanOrEqual 4.5
    }

    /** With a set of soft pastels, purple and blue came down to 3 here, which nobody tells apart. */
    @Test
    fun anyTwo_andAPlainTile_areToldApart_alsoBySightWithoutRedOrGreen() {
        for ((sight, matrix) in sights) {
            val seen = (labels + plain).map { (name, colour) -> name to lab(colour, matrix) }
            for (i in labels.indices) {
                for (j in i + 1 until seen.size) {
                    val distance = distance(seen[i].second, seen[j].second)
                    check(distance >= 15) { "$sight: ${seen[i].first} and ${seen[j].first} are only $distance apart" }
                }
            }
        }
    }

    private fun distance(
        a: List<Double>,
        b: List<Double>,
    ) = sqrt(a.zip(b).sumOf { (x, y) -> (x - y).pow(2) })

    /** CIELAB under daylight, of the colour as [matrix] lets it be seen. */
    private fun lab(
        colour: Color,
        matrix: List<List<Double>>,
    ): List<Double> {
        val linear = listOf(colour.red, colour.green, colour.blue).map { linear(it.toDouble()) }
        val seen = matrix.times(linear).map { it.coerceIn(0.0, 1.0) }
        val (x, y, z) = TO_XYZ.times(seen).map { if (it > 0.008856) cbrt(it) else 7.787 * it + 16.0 / 116 }
        return listOf(116 * y - 16, 500 * (x - y), 200 * (y - z))
    }

    private fun linear(value: Double) = if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

    private fun List<List<Double>>.times(vector: List<Double>) =
        map { row -> row.zip(vector).sumOf { (a, b) -> a * b } }

    private companion object {
        /** Already divided by the white of daylight. */
        val TO_XYZ =
            listOf(listOf(0.4339, 0.3763, 0.1899), listOf(0.2126, 0.7152, 0.0722), listOf(0.0177, 0.1095, 0.8728))

        /** Full red- and green-blindness after Machado, Oliveira and Fernandes, 2009. */
        val sights =
            mapOf(
                "everyone" to listOf(listOf(1.0, 0.0, 0.0), listOf(0.0, 1.0, 0.0), listOf(0.0, 0.0, 1.0)),
                "without green" to
                    listOf(
                        listOf(0.367322, 0.860646, -0.227968),
                        listOf(0.280085, 0.672501, 0.047413),
                        listOf(-0.011820, 0.042940, 0.968881),
                    ),
                "without red" to
                    listOf(
                        listOf(0.152286, 1.052583, -0.204868),
                        listOf(0.114503, 0.786281, 0.099216),
                        listOf(-0.003882, -0.048116, 1.051998),
                    ),
            )
    }
}
