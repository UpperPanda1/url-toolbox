package io.github.upperpanda1.urltoolbox.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Where the reader is in the shell, as plain data so the back rules are JVM tests.
 *
 * @property tab the tab that is showing, also while another screen is above it.
 * @property root the tab Back ends on: Scan, or Check when another app opened the link, so that Back
 *   returns to that app instead of starting the scanner.
 * @property cameFrom the tab that handed something over to [tab], such as a link to check; Back returns there.
 * @property above the screens opened above the tab: Settings, and Licences above that.
 */
data class ShellNavigation(
    val tab: TopLevelDestination = TopLevelDestination.SCAN,
    val root: TopLevelDestination = TopLevelDestination.SCAN,
    val cameFrom: TopLevelDestination? = null,
    val above: List<NavKey> = emptyList(),
) {
    /** What Back goes through, the screen on show last. */
    val backStack: List<NavKey>
        get() = listOfNotNull(root.key, cameFrom?.key, tab.key.takeIf { tab != root }) + above

    val canGoBack: Boolean get() = backStack.size > 1

    fun select(destination: TopLevelDestination) = copy(tab = destination, cameFrom = null, above = emptyList())

    /** A result in this tab sends the reader to another one, as "See in Check" and "Shorten" do. */
    fun handOver(to: TopLevelDestination) =
        select(to).copy(cameFrom = tab.takeIf { it != root && it != to && to != root })

    fun openedFromOutside() = ShellNavigation(tab = TopLevelDestination.CHECK, root = TopLevelDestination.CHECK)

    fun openSettings() = copy(above = listOf(SettingsKey))

    fun openLicences() = copy(above = listOf(SettingsKey, LicencesKey))

    fun back(): ShellNavigation =
        if (above.isEmpty()) copy(tab = cameFrom ?: root, cameFrom = null) else copy(above = above.dropLast(1))

    companion object {
        /** Every tab stays in memory, so its screen is as it was left when the reader comes back to it. */
        val retainedKeys: List<NavKey> = TopLevelDestination.entries.map { it.key }
    }
}
