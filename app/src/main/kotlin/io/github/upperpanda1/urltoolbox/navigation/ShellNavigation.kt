package io.github.upperpanda1.urltoolbox.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Where the reader is in the shell, as plain data so the back rules are JVM tests.
 *
 * @property tab the tab that is showing, also while another screen is above it.
 * @property root the tab Back ends on: Scan, or the one that something outside the app opened, such as Check for a
 *   shared link, so that Back returns to where the person came from instead of starting the scanner.
 * @property cameFrom the tab that handed something over to [tab], such as a link to check; Back returns there.
 * @property half what the Make tab shows; the choice lasts while the app is open.
 * @property halfBefore the half of Make that handed something over to the other one; Back returns there first.
 * @property above the screens opened above the tab: Settings, with Licences or Keys above it, or Keys alone.
 */
data class ShellNavigation(
    val tab: TopLevelDestination = TopLevelDestination.SCAN,
    val root: TopLevelDestination = TopLevelDestination.SCAN,
    val cameFrom: TopLevelDestination? = null,
    val half: MakeHalf = MakeHalf.QR_CODE,
    val halfBefore: MakeHalf? = null,
    val above: List<NavKey> = emptyList(),
) {
    /** What Back goes through, the screen on show last. */
    val backStack: List<NavKey>
        get() = listOfNotNull(root.key, cameFrom?.key, tab.key.takeIf { tab != root }) + above

    val canGoBack: Boolean get() = backStack.size > 1

    fun select(destination: TopLevelDestination) =
        copy(tab = destination, cameFrom = null, halfBefore = null, above = emptyList())

    fun choose(half: MakeHalf) = copy(half = half, halfBefore = null)

    /** A result in this tab sends the reader to another one, as "See in Check" and "Shorten" do. */
    fun handOver(to: TopLevelDestination) =
        select(to).copy(cameFrom = tab.takeIf { it != root && it != to && to != root })

    /** "Shorten" and "Make QR code": also from one half of Make to the other, as from a new short link to its code. */
    fun handOverToMake(to: MakeHalf) =
        if (tab == TopLevelDestination.MAKE) {
            copy(half = to, halfBefore = half.takeIf { it != to })
        } else {
            handOver(TopLevelDestination.MAKE).copy(half = to)
        }

    /** Something outside the app opened it [at] a tab; a new code is a QR code, not a short link. */
    fun openedFromOutside(at: TopLevelDestination = TopLevelDestination.CHECK) =
        ShellNavigation(
            tab = at,
            root = at,
            half = if (at == TopLevelDestination.MAKE) MakeHalf.QR_CODE else half,
        )

    fun openSettings() = copy(above = listOf(SettingsKey))

    fun openLicences() = copy(above = listOf(SettingsKey, LicencesKey))

    /** From Settings, Back returns there; from anywhere else, such as Make asking for a key, to where it was. */
    fun openKeys() = copy(above = above.filter { it == SettingsKey } + KeysKey)

    fun back(): ShellNavigation =
        when {
            above.isNotEmpty() -> copy(above = above.dropLast(1))
            halfBefore != null -> choose(halfBefore)
            else -> copy(tab = cameFrom ?: root, cameFrom = null)
        }

    companion object {
        /** Every tab stays in memory, so its screen is as it was left when the reader comes back to it. */
        val retainedKeys: List<NavKey> = TopLevelDestination.entries.map { it.key }
    }
}
