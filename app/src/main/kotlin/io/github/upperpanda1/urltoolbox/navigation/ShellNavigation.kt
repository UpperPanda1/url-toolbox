package io.github.upperpanda1.urltoolbox.navigation

import androidx.navigation3.runtime.NavKey

// Back stack rules for the shell, kept free of Compose so they are plain JVM tests.
// Scan is the root: another tab sits on top of it, so Back from any tab returns to Scan and Back
// from Scan leaves the app (Android's start-destination guidance). Settings is pushed on top.

/** Shows [destination], replacing whichever tab and pushed screens were showing. */
fun MutableList<NavKey>.selectTopLevel(destination: TopLevelDestination) {
    clear()
    add(ScanKey)
    if (destination != TopLevelDestination.SCAN) add(destination.key)
}

/** Opens Settings above the current tab, once. */
fun MutableList<NavKey>.openSettings() {
    if (lastOrNull() != SettingsKey) add(SettingsKey)
}

/** The tab to show as selected: the topmost tab in [backStack], so it stays lit under Settings. */
fun currentTopLevel(backStack: List<NavKey>): TopLevelDestination =
    backStack
        .asReversed()
        .firstNotNullOfOrNull { key -> TopLevelDestination.entries.firstOrNull { it.key == key } }
        ?: TopLevelDestination.SCAN
