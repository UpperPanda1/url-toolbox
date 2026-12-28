package io.github.upperpanda1.urltoolbox.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.remember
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
import io.github.upperpanda1.urltoolbox.core.designsystem.component.pixelTabMarker
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.navigation.CheckKey
import io.github.upperpanda1.urltoolbox.navigation.KeysKey
import io.github.upperpanda1.urltoolbox.navigation.LibraryKey
import io.github.upperpanda1.urltoolbox.navigation.LicencesKey
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf
import io.github.upperpanda1.urltoolbox.navigation.MakeKey
import io.github.upperpanda1.urltoolbox.navigation.ScanKey
import io.github.upperpanda1.urltoolbox.navigation.SettingsKey
import io.github.upperpanda1.urltoolbox.navigation.ShellNavigation
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination

/**
 * How something outside the app opened it: a shared or opened link, a shared picture, a shortcut or the tile.
 *
 * @property count one more for each of them, so that the same wish twice is two.
 * @property at the tab that takes it.
 */
data class Arrival(
    val count: Int = 0,
    val at: TopLevelDestination = TopLevelDestination.CHECK,
)

/**
 * The app frame: a navigation bar on phones and a rail from 600 dp, around the four tabs, starting at Scan
 * (ui-build-plan.md §3). Each tab keeps its state while another one shows.
 *
 * @param arrival what opened the app from outside; each one shows its tab once, even after a rotation.
 * @param onOpenLink opens a link in a real browser; false when there is none.
 * @param onCheckText hands a text to the Check screen.
 * @param onShortenLink hands a link to the Make tab, to be shortened.
 * @param onMakeCode hands a text to the Make tab, for a QR code.
 */
@Composable
fun UrlToolboxShell(
    modifier: Modifier = Modifier,
    arrival: Arrival = Arrival(),
    onOpenLink: (String) -> Boolean = { false },
    onCheckText: (ToCheck) -> Unit = {},
    onShortenLink: (String) -> Unit = {},
    onMakeCode: (String) -> Unit = {},
    screens: ShellScreens = remember { ShellScreens() },
) {
    var navigation by rememberSaveable(stateSaver = ShellNavigationSaver) { mutableStateOf(ShellNavigation()) }
    var handledArrivals by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(arrival) {
        if (arrival.count > handledArrivals) {
            handledArrivals = arrival.count
            navigation = navigation.openedFromOutside(arrival.at)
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
        val links = shellLinks({ navigation = it(navigation) }, onOpenLink, onCheckText, onShortenLink, onMakeCode)
        ShellNavDisplay(navigation, links, screens)
    }
}

/** @param go changes where the reader is. */
private fun shellLinks(
    go: (ShellNavigation.() -> ShellNavigation) -> Unit,
    onOpenLink: (String) -> Boolean,
    onCheckText: (ToCheck) -> Unit,
    onShortenLink: (String) -> Unit,
    onMakeCode: (String) -> Unit,
) = ShellLinks(
    go,
    result =
        ResultNavigation(
            onOpenLink,
            shorten = {
                onShortenLink(it)
                go { handOverToMake(MakeHalf.SHORT_LINK) }
            },
            check = {
                onCheckText(it)
                go { handOver(TopLevelDestination.CHECK) }
            },
            makeCode = {
                onMakeCode(it)
                go { handOverToMake(MakeHalf.QR_CODE) }
            },
        ),
)

@Composable
private fun ShellNavDisplay(
    navigation: ShellNavigation,
    links: ShellLinks,
    screens: ShellScreens,
) {
    // Decorating every tab, not only the ones Back goes through, is what keeps a hidden tab's ViewModel and
    // saved state alive: the decorators drop them once an entry leaves the list they are given.
    val retained = ShellNavigation.retainedKeys + navigation.above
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
                    entry<ScanKey> { screens.scan(links) }
                    entry<CheckKey> { screens.check(links) }
                    entry<MakeKey> {
                        // Within the tab, so it isn't a step NavDisplay could show.
                        BackHandler(enabled = navigation.halfBefore != null, onBack = links.back)
                        screens.make(navigation.half, links)
                    }
                    entry<LibraryKey> { screens.library(links) }
                    entry<SettingsKey> { screens.above(it, links) }
                    entry<LicencesKey> { screens.above(it, links) }
                    entry<KeysKey> { screens.above(it, links) }
                },
        )
    val entryOf = retained.zip(entries).toMap()
    NavDisplay(entries = navigation.backStack.map(entryOf::getValue), onBack = links.back)
}

/** Material's tab colours without its pill: [pixelTabMarker] draws the marker instead. */
@Composable
private fun tabColors(): NavigationSuiteItemColors =
    NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
        navigationRailItemColors = NavigationRailItemDefaults.colors(indicatorColor = Color.Transparent),
    )

/** The screens that open above a tab, by the names they are saved under. */
private val ABOVE = mapOf("settings" to SettingsKey, "licences" to LicencesKey, "keys" to KeysKey)

private const val CAME_FROM = 3
private const val HALF = 4
private const val HALF_BEFORE = 5

private val ShellNavigationSaver =
    listSaver<ShellNavigation, Any>(
        save = {
            listOf(
                it.tab.name,
                it.root.name,
                ABOVE.filterValues(it.above::contains).keys.joinToString(","),
                it.cameFrom?.name.orEmpty(),
                it.half.name,
                it.halfBefore?.name.orEmpty(),
            )
        },
        restore = { saved ->
            // The later ones are missing in what an earlier version of the app saved.
            fun half(at: Int) = MakeHalf.entries.firstOrNull { it.name == saved.getOrNull(at) }
            ShellNavigation(
                tab = TopLevelDestination.valueOf(saved[0] as String),
                root = TopLevelDestination.valueOf(saved[1] as String),
                cameFrom = TopLevelDestination.entries.firstOrNull { it.name == saved.getOrNull(CAME_FROM) },
                half = half(HALF) ?: MakeHalf.QR_CODE,
                halfBefore = half(HALF_BEFORE),
                // An earlier version saved a number.
                above = (saved[2] as? String).orEmpty().split(',').mapNotNull(ABOVE::get),
            )
        },
    )

private fun NavigationSuiteType.isRail() =
    this == NavigationSuiteType.NavigationRail ||
        this == NavigationSuiteType.WideNavigationRailCollapsed ||
        this == NavigationSuiteType.WideNavigationRailExpanded
