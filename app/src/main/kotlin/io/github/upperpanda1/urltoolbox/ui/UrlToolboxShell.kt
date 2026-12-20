package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.navigation.CheckKey
import io.github.upperpanda1.urltoolbox.navigation.LibraryKey
import io.github.upperpanda1.urltoolbox.navigation.MakeKey
import io.github.upperpanda1.urltoolbox.navigation.ScanKey
import io.github.upperpanda1.urltoolbox.navigation.SettingsKey
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination
import io.github.upperpanda1.urltoolbox.navigation.currentTopLevel
import io.github.upperpanda1.urltoolbox.navigation.openSettings
import io.github.upperpanda1.urltoolbox.navigation.selectTopLevel

/**
 * The app frame: a navigation bar on phones and a rail from 600 dp, around a Navigation 3 back stack
 * that starts at Scan (ui-build-plan.md §3).
 */
@Composable
fun UrlToolboxShell(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(ScanKey)
    val current = currentTopLevel(backStack)
    val layoutType = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfo())
    val labels = TopLevelDestination.entries.associateWith { stringResource(it.label) }

    NavigationSuiteScaffold(
        modifier = modifier.testTag(if (layoutType.isRail()) "shell_rail" else "shell_bar"),
        layoutType = layoutType,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                val label = labels.getValue(destination)
                item(
                    selected = destination == current,
                    onClick = { backStack.selectTopLevel(destination) },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("nav_$label"),
                )
            }
        },
    ) {
        ShellNavDisplay(backStack)
    }
}

@Composable
private fun ShellNavDisplay(backStack: NavBackStack<NavKey>) {
    val openSettings = { backStack.openSettings() }
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<ScanKey> { TopLevelPlaceholder(TopLevelDestination.SCAN, openSettings) }
                entry<CheckKey> { TopLevelPlaceholder(TopLevelDestination.CHECK, openSettings) }
                entry<MakeKey> { TopLevelPlaceholder(TopLevelDestination.MAKE, openSettings) }
                entry<LibraryKey> { TopLevelPlaceholder(TopLevelDestination.LIBRARY, openSettings) }
                entry<SettingsKey> {
                    PlaceholderScreen(
                        title = R.string.destination_settings,
                        testTag = "screen_Settings",
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
            },
    )
}

@Composable
private fun TopLevelPlaceholder(
    destination: TopLevelDestination,
    onOpenSettings: () -> Unit,
) {
    PlaceholderScreen(
        title = destination.label,
        testTag = "screen_${stringResource(destination.label)}",
        onOpenSettings = onOpenSettings,
    )
}

private fun NavigationSuiteType.isRail() =
    this == NavigationSuiteType.NavigationRail ||
        this == NavigationSuiteType.WideNavigationRailCollapsed ||
        this == NavigationSuiteType.WideNavigationRailExpanded
