package io.github.upperpanda1.urltoolbox.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext

/**
 * The app theme: Material You colours on Android 12+ when [dynamicColor] is on, otherwise the brand
 * fallback generated from Bubblegum; pixel type on display roles; fixed verdict colours.
 */
@Composable
fun UrlToolboxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> BrandDarkColorScheme
            else -> BrandLightColorScheme
        }
    CompositionLocalProvider(LocalVerdictColors provides if (darkTheme) DarkVerdictColors else LightVerdictColors) {
        MaterialTheme(colorScheme = colorScheme, typography = UrlToolboxTypography, content = content)
    }
}

private val BrandLightColorScheme: ColorScheme =
    lightColorScheme(
        primary = BrandLightPrimary,
        onPrimary = BrandLightOnPrimary,
        primaryContainer = BrandLightPrimaryContainer,
        onPrimaryContainer = BrandLightOnPrimaryContainer,
        inversePrimary = BrandLightInversePrimary,
        secondary = BrandLightSecondary,
        onSecondary = BrandLightOnSecondary,
        secondaryContainer = BrandLightSecondaryContainer,
        onSecondaryContainer = BrandLightOnSecondaryContainer,
        tertiary = BrandLightTertiary,
        onTertiary = BrandLightOnTertiary,
        tertiaryContainer = BrandLightTertiaryContainer,
        onTertiaryContainer = BrandLightOnTertiaryContainer,
        background = BrandLightBackground,
        onBackground = BrandLightOnBackground,
        surface = BrandLightSurface,
        onSurface = BrandLightOnSurface,
        surfaceVariant = BrandLightSurfaceVariant,
        onSurfaceVariant = BrandLightOnSurfaceVariant,
        surfaceTint = BrandLightSurfaceTint,
        inverseSurface = BrandLightInverseSurface,
        inverseOnSurface = BrandLightInverseOnSurface,
        error = BrandLightError,
        onError = BrandLightOnError,
        errorContainer = BrandLightErrorContainer,
        onErrorContainer = BrandLightOnErrorContainer,
        outline = BrandLightOutline,
        outlineVariant = BrandLightOutlineVariant,
        scrim = BrandLightScrim,
        surfaceBright = BrandLightSurfaceBright,
        surfaceContainer = BrandLightSurfaceContainer,
        surfaceContainerHigh = BrandLightSurfaceContainerHigh,
        surfaceContainerHighest = BrandLightSurfaceContainerHighest,
        surfaceContainerLow = BrandLightSurfaceContainerLow,
        surfaceContainerLowest = BrandLightSurfaceContainerLowest,
        surfaceDim = BrandLightSurfaceDim,
        primaryFixed = BrandLightPrimaryFixed,
        primaryFixedDim = BrandLightPrimaryFixedDim,
        onPrimaryFixed = BrandLightOnPrimaryFixed,
        onPrimaryFixedVariant = BrandLightOnPrimaryFixedVariant,
        secondaryFixed = BrandLightSecondaryFixed,
        secondaryFixedDim = BrandLightSecondaryFixedDim,
        onSecondaryFixed = BrandLightOnSecondaryFixed,
        onSecondaryFixedVariant = BrandLightOnSecondaryFixedVariant,
        tertiaryFixed = BrandLightTertiaryFixed,
        tertiaryFixedDim = BrandLightTertiaryFixedDim,
        onTertiaryFixed = BrandLightOnTertiaryFixed,
        onTertiaryFixedVariant = BrandLightOnTertiaryFixedVariant,
    )

private val BrandDarkColorScheme: ColorScheme =
    darkColorScheme(
        primary = BrandDarkPrimary,
        onPrimary = BrandDarkOnPrimary,
        primaryContainer = BrandDarkPrimaryContainer,
        onPrimaryContainer = BrandDarkOnPrimaryContainer,
        inversePrimary = BrandDarkInversePrimary,
        secondary = BrandDarkSecondary,
        onSecondary = BrandDarkOnSecondary,
        secondaryContainer = BrandDarkSecondaryContainer,
        onSecondaryContainer = BrandDarkOnSecondaryContainer,
        tertiary = BrandDarkTertiary,
        onTertiary = BrandDarkOnTertiary,
        tertiaryContainer = BrandDarkTertiaryContainer,
        onTertiaryContainer = BrandDarkOnTertiaryContainer,
        background = BrandDarkBackground,
        onBackground = BrandDarkOnBackground,
        surface = BrandDarkSurface,
        onSurface = BrandDarkOnSurface,
        surfaceVariant = BrandDarkSurfaceVariant,
        onSurfaceVariant = BrandDarkOnSurfaceVariant,
        surfaceTint = BrandDarkSurfaceTint,
        inverseSurface = BrandDarkInverseSurface,
        inverseOnSurface = BrandDarkInverseOnSurface,
        error = BrandDarkError,
        onError = BrandDarkOnError,
        errorContainer = BrandDarkErrorContainer,
        onErrorContainer = BrandDarkOnErrorContainer,
        outline = BrandDarkOutline,
        outlineVariant = BrandDarkOutlineVariant,
        scrim = BrandDarkScrim,
        surfaceBright = BrandDarkSurfaceBright,
        surfaceContainer = BrandDarkSurfaceContainer,
        surfaceContainerHigh = BrandDarkSurfaceContainerHigh,
        surfaceContainerHighest = BrandDarkSurfaceContainerHighest,
        surfaceContainerLow = BrandDarkSurfaceContainerLow,
        surfaceContainerLowest = BrandDarkSurfaceContainerLowest,
        surfaceDim = BrandDarkSurfaceDim,
        primaryFixed = BrandDarkPrimaryFixed,
        primaryFixedDim = BrandDarkPrimaryFixedDim,
        onPrimaryFixed = BrandDarkOnPrimaryFixed,
        onPrimaryFixedVariant = BrandDarkOnPrimaryFixedVariant,
        secondaryFixed = BrandDarkSecondaryFixed,
        secondaryFixedDim = BrandDarkSecondaryFixedDim,
        onSecondaryFixed = BrandDarkOnSecondaryFixed,
        onSecondaryFixedVariant = BrandDarkOnSecondaryFixedVariant,
        tertiaryFixed = BrandDarkTertiaryFixed,
        tertiaryFixedDim = BrandDarkTertiaryFixedDim,
        onTertiaryFixed = BrandDarkOnTertiaryFixed,
        onTertiaryFixedVariant = BrandDarkOnTertiaryFixedVariant,
    )
