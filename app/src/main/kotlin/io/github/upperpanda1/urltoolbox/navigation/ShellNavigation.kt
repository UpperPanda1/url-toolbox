package io.github.upperpanda1.urltoolbox.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Where the reader is in the shell, as plain data so the back rules are JVM tests.
 *
 * @property tab the tab that is showing, also while Settings is above it.
 * @property root the tab Back ends on: Scan, or Check when another app opened the link, so that Back
 *   returns to that app instead of starting the scanner.
 */
data class ShellNavigation(
    val tab: TopLevelDestination = TopLevelDestination.SCAN,
    val root: TopLevelDestination = TopLevelDestination.SCAN,
    val settingsOpen: Boolean = false,
) {
    /** What Back goes through, the screen on show last. */
    val backStack: List<NavKey>
        get() = listOfNotNull(root.key, tab.key.takeIf { tab != root }, SettingsKey.takeIf { settingsOpen })

    val canGoBack: Boolean get() = backStack.size > 1

    fun select(destination: TopLevelDestination) = copy(tab = destination, settingsOpen = false)

    fun openedFromOutside() = ShellNavigation(tab = TopLevelDestination.CHECK, root = TopLevelDestination.CHECK)

    fun openSettings() = copy(settingsOpen = true)

    fun back(): ShellNavigation = if (settingsOpen) copy(settingsOpen = false) else copy(tab = root)

    companion object {
        /** Every tab stays in memory, so its screen is as it was left when the reader comes back to it. */
        val retainedKeys: List<NavKey> = TopLevelDestination.entries.map { it.key }
    }
}
