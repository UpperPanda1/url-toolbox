package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.runtime.Composable
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.feature.check.CheckRoute
import io.github.upperpanda1.urltoolbox.feature.library.LibraryRoute
import io.github.upperpanda1.urltoolbox.feature.library.organise.OrganiseCard
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanRoute
import io.github.upperpanda1.urltoolbox.feature.settings.KeysRoute
import io.github.upperpanda1.urltoolbox.feature.settings.LicencesScreen
import io.github.upperpanda1.urltoolbox.feature.settings.SettingsRoute
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf

/** What a screen can ask the shell for. */
class ShellLinks(
    val openSettings: () -> Unit,
    val openLicences: () -> Unit,
    val openKeys: () -> Unit,
    val back: () -> Unit,
    val scan: () -> Unit,
    val chooseHalf: (MakeHalf) -> Unit,
    /** For results: open a link in a browser, or hand it to Check or Make. */
    val result: ResultNavigation,
)

/** The screens the shell shows; tests put stand-ins here, so they need neither Hilt nor a camera. */
class ShellScreens(
    val scan: @Composable (ShellLinks) -> Unit = { links ->
        // Saved items are the Library's; its card is lent to a scan's result.
        ScanRoute(links.openSettings, links.result, organise = { OrganiseCard(it) })
    },
    val check: @Composable (
        ShellLinks,
    ) -> Unit = { CheckRoute(it.openSettings, it.result.openLink, it.result.shorten, it.result.makeCode) },
    val make: @Composable (MakeHalf, ShellLinks) -> Unit = { half, links -> MakeTab(half, links) },
    val library: @Composable (ShellLinks) -> Unit = { LibraryRoute(it.openSettings, it.scan, it.result) },
    val settings: @Composable (ShellLinks) -> Unit = { SettingsRoute(it.back, it.openLicences, it.openKeys) },
    val licences: @Composable (ShellLinks) -> Unit = { LicencesScreen(it.back) },
    val keys: @Composable (ShellLinks) -> Unit = { KeysRoute(it.back, it.result.openLink) },
)
