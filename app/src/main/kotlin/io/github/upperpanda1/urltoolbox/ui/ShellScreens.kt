package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.feature.check.CheckRoute
import io.github.upperpanda1.urltoolbox.feature.library.LibraryRoute
import io.github.upperpanda1.urltoolbox.feature.library.organise.OrganiseCard
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanRoute
import io.github.upperpanda1.urltoolbox.feature.settings.KeysRoute
import io.github.upperpanda1.urltoolbox.feature.settings.LicencesScreen
import io.github.upperpanda1.urltoolbox.feature.settings.SettingsRoute
import io.github.upperpanda1.urltoolbox.navigation.KeysKey
import io.github.upperpanda1.urltoolbox.navigation.LicencesKey
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf
import io.github.upperpanda1.urltoolbox.navigation.SettingsKey
import io.github.upperpanda1.urltoolbox.navigation.ShellNavigation
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination

/**
 * What a screen can ask the shell for.
 *
 * @param go changes where the reader is.
 * @property result for results: open a link in a browser, or hand it to Check or Make.
 */
class ShellLinks(
    private val go: (ShellNavigation.() -> ShellNavigation) -> Unit,
    val result: ResultNavigation,
) {
    val openSettings = { go { openSettings() } }
    val openLicences = { go { openLicences() } }
    val openKeys = { go { openKeys() } }
    val back = { go { back() } }
    val scan = { go { select(TopLevelDestination.SCAN) } }
    val chooseHalf = { half: MakeHalf -> go { choose(half) } }
}

/** The screens the shell shows; tests put stand-ins here, so they need neither Hilt nor a camera. */
class ShellScreens(
    val scan: @Composable (ShellLinks) -> Unit = { links ->
        // Saved items are the Library's; its card is lent to a scan's result and to Check.
        ScanRoute(links.openSettings, links.result, organise = { OrganiseCard(it) })
    },
    val check: @Composable (ShellLinks) -> Unit = { links ->
        CheckRoute(
            links.openSettings,
            links.result.openLink,
            links.result.shorten,
            links.result.makeCode,
            links.openKeys,
            organise = { OrganiseCard(it) },
        )
    },
    val make: @Composable (MakeHalf, ShellLinks) -> Unit = { half, links -> MakeTab(half, links) },
    val library: @Composable (ShellLinks) -> Unit = { LibraryRoute(it.openSettings, it.scan, it.result) },
    /** Settings, and what opens from there. */
    val above: @Composable (NavKey, ShellLinks) -> Unit = { key, links ->
        when (key) {
            SettingsKey -> SettingsRoute(links.back, links.openLicences, links.openKeys, links.result.openLink)
            LicencesKey -> LicencesScreen(links.back)
            KeysKey -> KeysRoute(links.back, links.result.openLink)
        }
    },
)
