package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The screen with its real ViewModel and a real settings file. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val settings by lazy {
        SettingsRepository(
            PreferenceDataStoreFactory.create(scope = storeScope, produceFile = {
                folder.root.resolve("s.preferences_pb")
            }),
        )
    }
    private val scans = MutableStateFlow(12)
    private var full = false
    private val library =
        object : LibraryRepository {
            override fun historySize(): Flow<Int> = scans

            override suspend fun clearHistory() = if (full) null else scans.value.also { scans.value = 0 }

            override suspend fun save(scan: NewScan): SavedItem = error("not here")

            override suspend fun find(content: String): SavedItem? = null

            override suspend fun applyRetention(retention: HistoryRetention) = 0
        }

    @After
    fun tearDown() = storeScope.cancel()

    private val opened = mutableListOf<String>()

    private fun show(hasBrowser: Boolean = true) {
        val vm = SettingsViewModel(settings, library)
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                val state by vm.uiState.collectAsState()
                val openLink = { link: String -> hasBrowser.also { opened += link } }
                SettingsScreen(state, "1.0.0", vm::onEvent, {}, onOpenLicences = {}, onOpenKeys = {}, openLink) {}
            }
        }
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("Keep scans").assertExists() }.isSuccess
        }
    }

    private fun switch(text: String) = compose.onNode(hasText(text) and isToggleable())

    private fun <T> eventually(
        expected: T,
        flow: Flow<T>,
    ) = compose.waitUntil(5_000) {
        // The write finishes on the main thread, which is this one.
        compose.waitForIdle()
        runBlocking { flow.first() } == expected
    }

    @Test
    fun saveScans_isOn_andTurnsOff() {
        show()

        switch("Save scans automatically").assertIsOn().performClick()

        eventually(false, settings.saveScans)
        switch("Save scans automatically").assertIsOff()
    }

    @Test
    fun keepScans_isForever_andCanBeShorter() {
        show()
        compose.onNodeWithText("Forever").assertIsSelected()

        compose.onNodeWithText("For 30 days").performClick()

        eventually(HistoryRetention.DAYS_30, settings.historyRetention)
        compose.onNodeWithText("For 30 days").assertIsSelected()
    }

    @Test
    fun clearHistory_asksFirst_andSaysHowMany() {
        show()

        compose.onNodeWithText("Clear history").performScrollTo().performClick()
        compose.onNodeWithText("Clear history?").assertIsDisplayed()
        compose.onNodeWithText("12 scans are deleted. You can't undo this.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        scans.value shouldBe 12

        compose.onNodeWithText("Clear history").performClick()
        compose.onNodeWithText("Delete").performClick()
        eventually(0, scans)
        compose.onNodeWithText("There are no scans to clear.").assertExists()
        compose.onNodeWithText("Clear history").assertDoesNotExist()
    }

    @Test
    fun clearHistory_onAFullPhone_saysSo_untilItWorks() {
        full = true
        show()
        val clear = {
            compose.onNodeWithText("Clear history").performScrollTo().performClick()
            compose.onNodeWithText("Delete").performClick()
        }

        clear()
        compose.onNodeWithText("Couldn't delete them. The phone may be full.").assertExists()
        scans.value shouldBe 12

        full = false
        clear()
        compose.onNodeWithText("Couldn't delete them. The phone may be full.").assertDoesNotExist()
        scans.value shouldBe 0
    }

    @Test
    fun wallpaperColours_turnOff() {
        show()

        switch("Use my wallpaper's colours").performScrollTo().performClick()

        eventually(false, settings.dynamicColor)
    }

    @Test
    @Config(sdk = [30])
    fun wallpaperColours_areOnlyOfferedWhereAndroidHasThem() {
        show()

        compose.onNodeWithText("Use my wallpaper's colours").assertDoesNotExist()
    }

    @Test
    fun questions_openTheProjectsPage() {
        show()

        compose.onNodeWithText("Source code and questions").performScrollTo().performClick()

        opened shouldBe listOf("https://github.com/UpperPanda1/url-toolbox")
    }

    @Test
    fun questions_withoutABrowser_offerToCopyTheLink() {
        show(hasBrowser = false)

        compose.onNodeWithText("Source code and questions").performScrollTo().performClick()

        compose.onNodeWithText("No browser found. Copy the link instead?").assertIsDisplayed()
    }

    /** A licence whose text is missing would only show when someone opens it. */
    @Test
    fun everyLicence_hasItsText() {
        val texts =
            Licence.entries.associateWith { licence ->
                licence.open(ApplicationProvider.getApplicationContext()).bufferedReader().use { it.readText() }
            }

        texts.getValue(Licence.APP) shouldContain "GNU GENERAL PUBLIC LICENSE"
        texts.getValue(Licence.APACHE) shouldContain "Apache License"
        texts.getValue(Licence.PIXELIFY) shouldContain "SIL OPEN FONT LICENSE"
        texts.getValue(Licence.JETBRAINS) shouldContain "SIL OPEN FONT LICENSE"
        texts.getValue(Licence.CLEAR_URLS) shouldContain "GNU LESSER GENERAL PUBLIC LICENSE"
        texts.getValue(Licence.UNICODE) shouldContain "UNICODE LICENSE V3"
        texts.getValue(Licence.SUFFIXES) shouldContain "Mozilla Public License"
    }

    @Test
    fun aLicence_opensWhenAskedFor() {
        compose.setContent { UrlToolboxTheme(dynamicColor = false) { LicencesScreen(onBack = {}) } }

        compose.onNodeWithContentDescription("Show Apache-2.0").performClick()

        compose.waitUntil(5_000) {
            runCatching {
                compose.onNodeWithText("Version 2.0, January 2004", substring = true).assertExists()
            }.isSuccess
        }
    }
}
