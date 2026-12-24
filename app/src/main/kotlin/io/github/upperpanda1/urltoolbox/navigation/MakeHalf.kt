package io.github.upperpanda1.urltoolbox.navigation

import androidx.annotation.StringRes
import io.github.upperpanda1.urltoolbox.core.ui.R

/** The two halves of the Make tab, in the order of their words (ui-build-plan.md §7.3). */
enum class MakeHalf(
    @param:StringRes val label: Int,
) {
    QR_CODE(R.string.made_code),
    SHORT_LINK(R.string.short_link),
}
