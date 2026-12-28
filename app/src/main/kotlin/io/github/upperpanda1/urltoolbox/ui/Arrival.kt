package io.github.upperpanda1.urltoolbox.ui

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
