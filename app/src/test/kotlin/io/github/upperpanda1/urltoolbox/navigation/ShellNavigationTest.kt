package io.github.upperpanda1.urltoolbox.navigation

import androidx.navigation3.runtime.NavKey
import io.kotest.matchers.shouldBe
import org.junit.Test

class ShellNavigationTest {
    @Test
    fun selectTopLevel_scan_leavesOnlyStartDestination() {
        val stack = mutableListOf<NavKey>(ScanKey, LibraryKey, SettingsKey)

        stack.selectTopLevel(TopLevelDestination.SCAN)

        stack shouldBe listOf(ScanKey)
    }

    @Test
    fun selectTopLevel_otherTab_sitsAboveStartSoBackReturnsToScan() {
        val stack = mutableListOf<NavKey>(ScanKey)

        stack.selectTopLevel(TopLevelDestination.CHECK)

        stack shouldBe listOf(ScanKey, CheckKey)
    }

    @Test
    fun selectTopLevel_switchingTabs_replacesPreviousTab() {
        val stack = mutableListOf<NavKey>(ScanKey, CheckKey, SettingsKey)

        stack.selectTopLevel(TopLevelDestination.MAKE)

        stack shouldBe listOf(ScanKey, MakeKey)
    }

    @Test
    fun openSettings_pushesOnceAboveCurrentTab() {
        val stack = mutableListOf<NavKey>(ScanKey, LibraryKey)

        stack.openSettings()
        stack.openSettings()

        stack shouldBe listOf(ScanKey, LibraryKey, SettingsKey)
    }

    @Test
    fun currentTopLevel_followsTopmostTabEvenUnderSettings() {
        currentTopLevel(listOf(ScanKey)) shouldBe TopLevelDestination.SCAN
        currentTopLevel(listOf(ScanKey, MakeKey)) shouldBe TopLevelDestination.MAKE
        currentTopLevel(listOf(ScanKey, LibraryKey, SettingsKey)) shouldBe TopLevelDestination.LIBRARY
        currentTopLevel(emptyList()) shouldBe TopLevelDestination.SCAN
    }

    @Test
    fun topLevelDestinations_areInDesignOrder() {
        TopLevelDestination.entries.map { it.key } shouldBe listOf(ScanKey, CheckKey, MakeKey, LibraryKey)
    }
}
