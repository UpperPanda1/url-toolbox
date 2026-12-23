package io.github.upperpanda1.urltoolbox.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.pixelOutline

/** How much a [PixelButton] stands out: one filled per screen at most (ui-ux.md §3.6). */
enum class PixelButtonStyle { Filled, Tonal, Outlined }

/**
 * A Material button drawn as a key of a small gadget: stepped corners and a darker lip that the face sinks onto
 * while pressed. Size, padding, role, focus and the 48 dp touch target are Material's own; the lip is part of
 * the button's 40 dp, so it takes no more room than a plain one.
 */
@Composable
fun PixelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.Outlined,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit,
) {
    val look = style.look()
    val pressed by interactionSource.collectIsPressedAsState()
    val drop = if (pressed) LIP else 0.dp
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = SHAPE,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = look.content),
        elevation = null,
        contentPadding = PaddingValues(),
        interactionSource = interactionSource,
    ) {
        Box(
            Modifier
                .defaultMinSize(ButtonDefaults.MinWidth, ButtonDefaults.MinHeight)
                .drawBehind { drawKey(look, drop.toPx()) }
                .padding(ButtonDefaults.ContentPadding)
                .offset(y = drop - LIP / 2),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.layout
                .Row(content = content)
        }
    }
}

private class KeyLook(
    val face: Color,
    val content: Color,
    val lip: Color,
    val outlined: Boolean = false,
)

@Composable
private fun PixelButtonStyle.look(): KeyLook {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        PixelButtonStyle.Filled -> KeyLook(scheme.primary, scheme.onPrimary, lipOf(scheme.primary))
        PixelButtonStyle.Tonal ->
            KeyLook(scheme.secondaryContainer, scheme.onSecondaryContainer, lipOf(scheme.secondaryContainer))
        PixelButtonStyle.Outlined ->
            KeyLook(scheme.surface, scheme.onSurfaceVariant, MaterialTheme.pixelOutline, outlined = true)
    }
}

private fun lipOf(face: Color): Color = Color.Black.copy(alpha = LIP_SHADE).compositeOver(face)

/** The lip fills the whole key; the face covers all but its lower edge, or sits lower while pressed. */
private fun DrawScope.drawKey(
    look: KeyLook,
    drop: Float,
) {
    val lip = LIP.toPx()

    fun stepped(
        size: Size,
        color: Color,
    ) = drawOutline(SHAPE.createOutline(size, layoutDirection, this), color)
    inset(left = 0f, top = drop, right = 0f, bottom = 0f) { stepped(size, look.lip) }
    val edge = if (look.outlined) OUTLINE.toPx() else 0f
    inset(left = edge, top = drop + edge, right = edge, bottom = maxOf(lip - drop, edge)) { stepped(size, look.face) }
}

private val SHAPE = SteppedCornerShape(steps = 1)
private val LIP = 3.dp
private val OUTLINE = 1.dp
private const val LIP_SHADE = 0.28f
