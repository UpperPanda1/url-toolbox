package io.github.upperpanda1.urltoolbox.core.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.upperpanda1.urltoolbox.core.designsystem.art.LinkyPose
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/** Which fill a verdict card uses; the colours themselves come from the theme's verdict colours. */
enum class VerdictTone { Safe, Neutral, Caution, Danger }

/** Everything a verdict shows besides its link: a word, a Linky pose and a colour (ui-build-plan.md §4.8). */
data class VerdictLook(
    @param:StringRes val word: Int,
    val pose: LinkyPose,
    val tone: VerdictTone,
) {
    /** The mark for lists, where the whole card has no room. */
    val glyph: ImageVector
        get() =
            when (tone) {
                VerdictTone.Safe, VerdictTone.Neutral -> PixelIcons.VerdictInfo
                VerdictTone.Caution -> PixelIcons.VerdictCaution
                VerdictTone.Danger -> PixelIcons.VerdictDanger
            }
}

fun Verdict.look(): VerdictLook =
    when (this) {
        Verdict.SAFE -> VerdictLook(R.string.verdict_safe, LinkyPose.Happy, VerdictTone.Safe)
        Verdict.LOOKS_OKAY -> VerdictLook(R.string.verdict_looks_okay, LinkyPose.Happy, VerdictTone.Safe)
        Verdict.UNKNOWN -> VerdictLook(R.string.verdict_unknown, LinkyPose.Curious, VerdictTone.Neutral)
        Verdict.CAUTION -> VerdictLook(R.string.verdict_caution, LinkyPose.Wary, VerdictTone.Caution)
        Verdict.DANGER -> VerdictLook(R.string.verdict_danger, LinkyPose.Alarmed, VerdictTone.Danger)
    }
