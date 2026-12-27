package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.upperpanda1.urltoolbox.core.designsystem.R

/** Pixelify Sans (OFL-1.1), variable weight 400–700. Display and headline roles only. */
val PixelifySans =
    FontFamily(
        variableFont(R.font.pixelify_sans, FontWeight.Normal),
        variableFont(R.font.pixelify_sans, FontWeight.Medium),
        variableFont(R.font.pixelify_sans, FontWeight.Bold),
    )

/** JetBrains Mono (OFL-1.1), subset, ligatures removed. For URLs and raw codes. */
val JetBrainsMono =
    FontFamily(
        variableFont(R.font.jetbrains_mono, FontWeight.Normal),
        variableFont(R.font.jetbrains_mono, FontWeight.Bold),
    )

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variableFont(
    resId: Int,
    weight: FontWeight,
) = Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Default = Typography()

/** Without joined letters: "fi" would be one shape that reads as an A (ui-build-plan.md §12.7). */
private fun TextStyle.pixel() =
    copy(
        fontFamily = PixelifySans,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        fontFeatureSettings = "liga 0",
    )

/**
 * Material 3's type scale with Pixelify Sans on the display and headline roles (all 24 sp or larger)
 * and the platform font everywhere else (ui-ux.md §3.2).
 */
val UrlToolboxTypography =
    Default.copy(
        displayLarge = Default.displayLarge.pixel(),
        displayMedium = Default.displayMedium.pixel(),
        displaySmall = Default.displaySmall.pixel(),
        headlineLarge = Default.headlineLarge.pixel(),
        headlineMedium = Default.headlineMedium.pixel(),
        headlineSmall = Default.headlineSmall.pixel(),
    )

/**
 * URLs and raw codes. Ligatures are off so every character shows as itself, which matters when the
 * reader is judging a lookalike domain. Callers bold the registrable domain.
 */
val UrlTextStyle =
    TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "calt 0, liga 0",
    )
