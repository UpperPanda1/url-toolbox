package io.github.upperpanda1.urltoolbox.navigation

import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination.CHECK
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination.LIBRARY
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination.MAKE
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination.SCAN
import io.kotest.matchers.shouldBe
import org.junit.Test

class ShellNavigationTest {
    private val start = ShellNavigation()

    @Test
    fun start_isScanAlone() {
        start.backStack shouldBe listOf(ScanKey)
        start.canGoBack shouldBe false
    }

    @Test
    fun select_otherTab_sitsAboveScanSoBackReturnsThere() {
        val check = start.select(CHECK)

        check.backStack shouldBe listOf(ScanKey, CheckKey)
        check.back().backStack shouldBe listOf(ScanKey)
        check.select(MAKE).backStack shouldBe listOf(ScanKey, MakeKey)
        check.select(SCAN).backStack shouldBe listOf(ScanKey)
    }

    @Test
    fun openSettings_isAboveTheTabAndClosesOnBackOrTabChange() {
        val settings = start.select(LIBRARY).openSettings()

        settings.backStack shouldBe listOf(ScanKey, LibraryKey, SettingsKey)
        settings.tab shouldBe LIBRARY
        settings.openSettings() shouldBe settings
        settings.back().backStack shouldBe listOf(ScanKey, LibraryKey)
        settings.select(LIBRARY).backStack shouldBe listOf(ScanKey, LibraryKey)
        settings.select(CHECK).backStack shouldBe listOf(ScanKey, CheckKey)
    }

    @Test
    fun openLicences_isAboveSettings_andBackGoesThroughBoth() {
        val licences = start.select(LIBRARY).openSettings().openLicences()

        licences.backStack shouldBe listOf(ScanKey, LibraryKey, SettingsKey, LicencesKey)
        licences.back().backStack shouldBe listOf(ScanKey, LibraryKey, SettingsKey)
        licences.back().back().backStack shouldBe listOf(ScanKey, LibraryKey)
        licences.select(CHECK).backStack shouldBe listOf(ScanKey, CheckKey)
    }

    /** A link shared from another app: Back must return to that app, not open the camera. */
    @Test
    fun openedFromOutside_isCheckAlone() {
        val shared = start.openedFromOutside()

        shared.backStack shouldBe listOf(CheckKey)
        shared.canGoBack shouldBe false
        shared.openSettings().back() shouldBe shared
    }

    @Test
    fun openedFromOutside_thenAnotherTab_backGoesToCheckFirst() {
        val library = start.openedFromOutside().select(LIBRARY)

        library.backStack shouldBe listOf(CheckKey, LibraryKey)
        library.back().backStack shouldBe listOf(CheckKey)
    }

    /** "See in Check" from the Library: Back returns to the Library, not to the camera. */
    @Test
    fun handOver_backReturnsToTheTabItCameFrom() {
        val check = start.select(LIBRARY).handOver(CHECK)

        check.tab shouldBe CHECK
        check.backStack shouldBe listOf(ScanKey, LibraryKey, CheckKey)
        check.back() shouldBe start.select(LIBRARY)
        check.openSettings().back() shouldBe check
    }

    @Test
    fun handOver_twice_goesBackOneTabThenToTheStart() {
        val make = start.select(LIBRARY).handOver(CHECK).handOver(MAKE)

        make.backStack shouldBe listOf(ScanKey, CheckKey, MakeKey)
        make.back().back() shouldBe start
    }

    @Test
    fun handOver_fromTheStartOrToIt_isAPlainTabChange() {
        start.handOver(CHECK) shouldBe start.select(CHECK)
        val shared = start.openedFromOutside()
        shared.handOver(MAKE).backStack shouldBe listOf(CheckKey, MakeKey)
        shared.select(LIBRARY).handOver(CHECK) shouldBe shared
    }

    @Test
    fun select_afterAHandOver_forgetsWhereItCameFrom() {
        start.select(LIBRARY).handOver(CHECK).select(MAKE) shouldBe start.select(MAKE)
        start.select(LIBRARY).handOver(CHECK).openedFromOutside() shouldBe start.openedFromOutside()
    }

    @Test
    fun back_onTheStart_staysThere() {
        start.back() shouldBe start
    }

    @Test
    fun topLevelDestinations_areInDesignOrder() {
        TopLevelDestination.entries.map { it.key } shouldBe listOf(ScanKey, CheckKey, MakeKey, LibraryKey)
    }
}
