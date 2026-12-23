package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItemColors
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.core.designsystem.component.pixelTabMarker
import io.github.upperpanda1.urltoolbox.feature.check.CheckRoute
import io.github.upperpanda1.urltoolbox.navigation.CheckKey
import io.github.upperpanda1.urltoolbox.navigation.LibraryKey
import io.github.upperpanda1.urltoolbox.navigation.MakeKey
import io.github.upperpanda1.urltoolbox.navigation.ScanKey
import io.github.upperpanda1.urltoolbox.navigation.SettingsKey
import io.github.upperpanda1.urltoolbox.navigation.ShellNavigation
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination

/**
 * The app frame: a navigation bar on phones and a rail from 600 dp, around the four tabs, starting at Scan
 * (ui-build-plan.md §3). Each tab keeps its state while another one shows.
 *
 * @param checkRequests how many shared or opened links the activity routed to Check; each new one
 *   opens the Check tab once, even after a rotation.
 * @param onOpenLink opens a link in a real browser; false when there is none.
 * @param checkScreen the Check tab's content; tests pass a stand-in so they need no Hilt.
 */
@Composable
fun UrlToolboxShell(
    modifier: Modifier = Modifier,
    checkRequests: Int = 0,
    onOpenLink: (String) -> Boolean = { false },
    checkScreen: @Composable (onOpenSettings: () -> Unit) -> Unit = { CheckRoute(it, onOpenLink) },
) {
    var navigation by rememberSaveable(stateSaver = ShellNavigationSaver) { mutableStateOf(ShellNavigation()) }
    var handledCheckRequests by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(checkRequests) {
        if (checkRequests > handledCheckRequests) {
            handledCheckRequests = checkRequests
            navigation = navigation.openedFromOutside()
        }
    }
    val layoutType = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfo())
    val itemColors = tabColors()
    val markerColor = MaterialTheme.colorScheme.secondaryContainer
    val labels = TopLevelDestination.entries.associateWith { stringResource(it.label) }

    NavigationSuiteScaffold(
        modifier = modifier.testTag(if (layoutType.isRail()) "shell_rail" else "shell_bar"),
        layoutType = layoutType,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                val label = labels.getValue(destination)
                item(
                    selected = destination == navigation.tab,
                    onClick = { navigation = navigation.select(destination) },
                    icon = {
                        Icon(
                            destination.icon,
                            contentDescription = null,
                            modifier =
                                if (destination ==
                                    navigation.tab
                                ) {
                                    Modifier.pixelTabMarker(markerColor)
                                } else {
                                    Modifier
                                },
                        )
                    },
                    colors = itemColors,
                    label = { Text(label) },
                    modifier = Modifier.testTag("nav_$label"),
                )
            }
        },
    ) {
        ShellNavDisplay(navigation, onNavigate = { navigation = it }, checkScreen)
    }
}

@Composable
private fun ShellNavDisplay(
    navigation: ShellNavigation,
    onNavigate: (ShellNavigation) -> Unit,
    checkScreen: @Composable (onOpenSettings: () -> Unit) -> Unit,
) {
    val current by rememberUpdatedState(navigation)
    val openSettings = { onNavigate(current.openSettings()) }
    val goBack = { onNavigate(current.back()) }
    // Decorating every tab, not only the ones Back goes through, is what keeps a hidden tab's ViewModel and
    // saved state alive: the decorators drop them once an entry leaves the list they are given.
    val retained = ShellNavigation.retainedKeys + listOfNotNull(SettingsKey.takeIf { navigation.settingsOpen })
    val entries =
        rememberDecoratedNavEntries(
            backStack = retained,
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            entryProvider =
                entryProvider {
                    entry<ScanKey> { TopLevelPlaceholder(TopLevelDestination.SCAN, openSettings) }
                    entry<CheckKey> { checkScreen(openSettings) }
                    entry<MakeKey> { TopLevelPlaceholder(TopLevelDestination.MAKE, openSettings) }
                    entry<LibraryKey> { TopLevelPlaceholder(TopLevelDestination.LIBRARY, openSettings) }
                    entry<SettingsKey> {
                        PlaceholderScreen(
                            title = R.string.destination_settings,
                            testTag = "screen_Settings",
                            onBack = goBack,
                        )
                    }
                },
        )
    val entryOf = retained.zip(entries).toMap()
    NavDisplay(entries = navigation.backStack.map(entryOf::getValue), onBack = goBack)
}

/** Material's tab colours without its pill: [pixelTabMarker] draws the marker instead. */
@Composable
private fun tabColors(): NavigationSuiteItemColors =
    NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
        navigationRailItemColors = NavigationRailItemDefaults.colors(indicatorColor = Color.Transparent),
    )

private val ShellNavigationSaver =
    listSaver<ShellNavigation, Any>(
        save = { listOf(it.tab.name, it.root.name, it.settingsOpen) },
        restore = {
            ShellNavigation(
                TopLevelDestination.valueOf(it[0] as String),
                TopLevelDestination.valueOf(it[1] as String),
                it[2] as Boolean,
            )
        },
    )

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
