package io.github.upperpanda1.urltoolbox.core.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.LabelColors
import io.github.upperpanda1.urltoolbox.core.model.LabelColor

/** A label's colour and what it is called. */
data class LabelLook(
    val color: Color,
    @param:StringRes val name: Int,
)

fun LabelColor.look(): LabelLook =
    when (this) {
        LabelColor.PINK -> LabelLook(LabelColors.pink, R.string.label_pink)
        LabelColor.PURPLE -> LabelLook(LabelColors.purple, R.string.label_purple)
        LabelColor.BLUE -> LabelLook(LabelColors.blue, R.string.label_blue)
        LabelColor.TEAL -> LabelLook(LabelColors.teal, R.string.label_teal)
        LabelColor.BROWN -> LabelLook(LabelColors.brown, R.string.label_brown)
    }
