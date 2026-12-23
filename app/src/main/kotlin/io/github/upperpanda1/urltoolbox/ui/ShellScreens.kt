package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.runtime.Composable
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.feature.check.CheckRoute
import io.github.upperpanda1.urltoolbox.feature.library.LibraryRoute
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanRoute
import io.github.upperpanda1.urltoolbox.feature.settings.LicencesScreen
import io.github.upperpanda1.urltoolbox.feature.settings.SettingsRoute

/** What a screen can ask the shell for. */
class ShellLinks(
    val openSettings: () -> Unit,
    val openLicences: () -> Unit,
    val back: () -> Unit,
    val scan: () -> Unit,
    /** For results: open a link in a browser, or hand a text to Check. */
    val result: ResultNavigation,
)

/** The screens the shell shows; tests put stand-ins here, so they need neither Hilt nor a camera. */
class ShellScreens(
    val scan: @Composable (ShellLinks) -> Unit = { ScanRoute(it.openSettings, it.result) },
    val check: @Composable (ShellLinks) -> Unit = { CheckRoute(it.openSettings, it.result.openLink) },
    val library: @Composable (ShellLinks) -> Unit = { LibraryRoute(it.openSettings, it.scan, it.result) },
    val settings: @Composable (ShellLinks) -> Unit = { SettingsRoute(it.back, it.openLicences) },
    val licences: @Composable (ShellLinks) -> Unit = { LicencesScreen(it.back) },
)
