package io.github.upperpanda1.urltoolbox.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.art.Linky
import io.github.upperpanda1.urltoolbox.core.designsystem.art.LinkyPose
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.CodeIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.verdictColors
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Golden images for the design system; every PNG is opened and checked when recorded (testing.md layer 4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xxhdpi")
class DesignSystemScreenshotTest {
    @Test
    fun themeSwatches_light() = capture("themeSwatches_light") { Swatches(darkTheme = false, dynamicColor = false) }

    @Test
    fun themeSwatches_dark() = capture("themeSwatches_dark") { Swatches(darkTheme = true, dynamicColor = false) }

    @Test
    @Config(sdk = [26])
    fun themeSwatches_fallbackApi26() =
        capture("themeSwatches_fallbackApi26") {
            Swatches(darkTheme = false, dynamicColor = true)
        }

    @Test
    fun themeSwatches_fontScale2() =
        capture(
            "themeSwatches_fontScale2",
            RoborazziComposeOptions.Builder().fontScale(2f).build(),
        ) { Swatches(darkTheme = false, dynamicColor = false) }

    @Test
    fun steppedCornerCard_light() =
        capture("steppedCornerCard_light") {
            UrlToolboxTheme(darkTheme = false, dynamicColor = false) {
                Surface {
                    Box(Modifier.padding(Spacing.l)) {
                        Box(
                            Modifier
                                .size(width = 240.dp, height = 120.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, SteppedCornerShape())
                                .border(2.dp, MaterialTheme.verdictColors.outline, SteppedCornerShape()),
                        )
                    }
                }
            }
        }

    @Test
    fun pixelIcons_light() =
        capture("pixelIcons_light") {
            UrlToolboxTheme(darkTheme = false, dynamicColor = false) {
                Surface {
                    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                        IconRow(24.dp)
                        IconRow(48.dp)
                    }
                }
            }
        }

    @Test
    fun pixelButtons_light() = capture("pixelButtons_light") { ButtonSheet(darkTheme = false) }

    @Test
    fun pixelButtons_dark() = capture("pixelButtons_dark") { ButtonSheet(darkTheme = true) }

    @Test
    fun pixelButtons_fontScale2() =
        capture("pixelButtons_fontScale2", RoborazziComposeOptions.Builder().fontScale(2f).build()) {
            ButtonSheet(darkTheme = false)
        }

    @Test
    fun linky_light() = capture("linky_light") { LinkySheet(darkTheme = false) }

    @Test
    fun linky_dark() = capture("linky_dark") { LinkySheet(darkTheme = true) }

    private fun capture(
        name: String,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
        content: @Composable () -> Unit,
    ) = captureRoboImage("src/test/screenshots/$name.png", roborazziComposeOptions = options, content = content)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconRow(size: Dp) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        for (icon: ImageVector in PixelIcons.all + CodeIcons.all) {
            Icon(icon, contentDescription = icon.name, modifier = Modifier.size(size))
        }
    }
}

/** Each button style at rest and pressed, beside Material's own button for size. The ripple is off:
 * its sparkle is random, so no two pictures would match. */
@Composable
private fun ButtonSheet(darkTheme: Boolean) {
    UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = false) {
        CompositionLocalProvider(LocalRippleConfiguration provides null) {
            Surface {
                Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    PixelButtonStyle.entries.forEach { style ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            PixelButton(onClick = {}, style = style) { Text("Open") }
                            PixelButton(
                                onClick = {},
                                style = style,
                                interactionSource = pressedSource(),
                            ) { Text("Open") }
                            Button(onClick = {}) { Text("Open") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun pressedSource(): MutableInteractionSource = remember { PressedSource }

/** An interaction source that reports one press and never a release. */
private object PressedSource : MutableInteractionSource {
    override val interactions = flowOf(PressInteraction.Press(Offset.Zero))

    override suspend fun emit(interaction: Interaction) = Unit

    override fun tryEmit(interaction: Interaction) = true
}

/** Every pose at empty-state and card size, on the surface and on each verdict fill. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkySheet(darkTheme: Boolean) {
    UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = false) {
        Surface {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    LinkyPose.entries.forEach { Linky(it, pixel = 4.dp) }
                }
                val v = MaterialTheme.verdictColors
                listOf(null, v.safe, v.caution, v.danger).forEach { fill ->
                    FlowRow(
                        Modifier
                            .background(fill ?: MaterialTheme.colorScheme.surfaceContainerHigh, SteppedCornerShape())
                            .padding(Spacing.s),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                    ) {
                        LinkyPose.entries.forEach { Linky(it) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(
    darkTheme: Boolean,
    dynamicColor: Boolean,
) {
    UrlToolboxTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
        Surface {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text("URL Toolbox", style = MaterialTheme.typography.displaySmall)
                Text("Check a link", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Body text stays in the system font so it follows the reader's settings.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    buildAnnotatedString {
                        append("https://shop.")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("example.co.uk") }
                        append("/deal?id=1Il0O")
                    },
                    style = UrlTextStyle,
                )
                val c = MaterialTheme.colorScheme
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    Chip("primary", c.primary, c.onPrimary)
                    Chip("primaryContainer", c.primaryContainer, c.onPrimaryContainer)
                    Chip("secondary", c.secondary, c.onSecondary)
                    Chip("tertiary", c.tertiary, c.onTertiary)
                    Chip("tertiaryContainer", c.tertiaryContainer, c.onTertiaryContainer)
                    Chip("surfaceContainer", c.surfaceContainer, c.onSurface)
                    Chip("error", c.error, c.onError)
                }
                val v = MaterialTheme.verdictColors
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Verdict("Looks okay", v.safe)
                    Verdict("Careful", v.caution)
                    Verdict("Danger", v.danger)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    for (icon in PixelIcons.all + CodeIcons.all) Icon(icon, contentDescription = icon.name)
                }
            }
        }
    }
}

@Composable
private fun Chip(
    label: String,
    fill: Color,
    ink: Color,
) {
    Text(
        label,
        color = ink,
        style = MaterialTheme.typography.labelMedium,
        modifier =
            Modifier
                .background(fill, MaterialTheme.shapes.small)
                .padding(horizontal = Spacing.s, vertical = Spacing.xs),
    )
}

@Composable
private fun Verdict(
    label: String,
    fill: Color,
) {
    val v = MaterialTheme.verdictColors
    Text(
        label,
        color = v.onVerdict,
        style = MaterialTheme.typography.labelLarge,
        modifier =
            Modifier
                .width(110.dp)
                .background(fill, SteppedCornerShape())
                .border(2.dp, v.outline, SteppedCornerShape())
                .padding(Spacing.m),
    )
}
