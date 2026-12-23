package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Semantic verdict colours, fixed in hue (ui-build-plan.md §2.1). Colour is never the only signal:
 * every verdict also has an icon and a word.
 *
 * @property onVerdict text and icons drawn on any of the three fills.
 * @property outline the 2 dp edge every verdict fill gets; needed in the light theme, where Mint and
 *   Lemon are too pale to edge themselves.
 */
@Immutable
data class VerdictColors(
    val safe: Color,
    val caution: Color,
    val danger: Color,
    val onVerdict: Color,
    val outline: Color,
)

private val MintChip = Color(0xFF4FC9A4)
private val LemonDrop = Color(0xFFFFC94D)
private val Cherry = Color(0xFFE5484D)
private val DeepPlum = Color(0xFF1A0E20)

internal val LightVerdictColors =
    VerdictColors(
        safe = MintChip,
        caution = LemonDrop,
        danger = Cherry,
        onVerdict = DeepPlum,
        outline = DeepPlum,
    )

internal val DarkVerdictColors = LightVerdictColors.copy(outline = Color.Transparent)

val LocalVerdictColors = staticCompositionLocalOf { LightVerdictColors }

/** The verdict colours of the current [UrlToolboxTheme]. */
@Suppress("UnusedReceiverParameter") // Reads like the other MaterialTheme properties.
val MaterialTheme.verdictColors: VerdictColors
    @Composable
    @ReadOnlyComposable
    get() = LocalVerdictColors.current

/**
 * The line around pixel shapes that have no strong fill of their own: outlined keys and the neutral card. In
 * light themes it is the darker of Material's line colours, so it reads as drawn; in dark ones that would glare.
 */
val MaterialTheme.pixelOutline: Color
    @Composable
    @ReadOnlyComposable
    get() = if (colorScheme.surface.luminance() > HALF) colorScheme.onSurfaceVariant else colorScheme.outline

private const val HALF = 0.5f

/** WCAG 2.x contrast ratio between two opaque colours, from 1.0 to 21.0, in either order. */
internal fun contrastRatio(
    a: Color,
    b: Color,
): Double {
    val la = a.luminance().toDouble()
    val lb = b.luminance().toDouble()
    return (maxOf(la, lb) + RELATIVE_LUMINANCE_OFFSET) / (minOf(la, lb) + RELATIVE_LUMINANCE_OFFSET)
}

private const val RELATIVE_LUMINANCE_OFFSET = 0.05
