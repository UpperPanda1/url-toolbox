package io.github.upperpanda1.urltoolbox.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons

/** The four tools in the navigation bar or rail, in design order (ui-ux.md §4). Scan is the start. */
enum class TopLevelDestination(
    val key: NavKey,
    @param:StringRes val label: Int,
    val icon: ImageVector,
) {
    SCAN(ScanKey, R.string.destination_scan, PixelIcons.Scan),
    CHECK(CheckKey, R.string.destination_check, PixelIcons.Check),
    MAKE(MakeKey, R.string.destination_make, PixelIcons.Make),
    LIBRARY(LibraryKey, R.string.destination_library, PixelIcons.Library),
}
