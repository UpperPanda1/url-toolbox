package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.upperpanda1.urltoolbox.core.data.transfer.ImportSummary
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryContents
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** The card Library in every state that looks different (ui-build-plan.md §12.4). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xhdpi")
class LibraryCardScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private class Look(
        val dark: Boolean = false,
        val wallpaper: Boolean = false,
        val fontScale: Float = 1f,
    )

    private fun shot(
        name: String,
        state: TransferUiState,
        look: Look = Look(),
    ) {
        // Unlike Compose's own override, this reaches the dialogs, too.
        RuntimeEnvironment.setFontScale(look.fontScale)
        compose.setContent {
            UrlToolboxTheme(look.dark, look.wallpaper) { SettingsWithLibrary(library = state) }
        }
        val key = if (state.doing == null) "Import" else "Cancel"
        val isKey = hasText(key) and hasClickAction() and !hasAnyAncestor(isDialog())
        compose.onNode(isKey).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/settings_library_$name.png")
    }

    private val everything =
        ImportSummary(
            Instant.parse("2026-12-27T10:00:00Z"),
            total = 52,
            added = 35,
            completed = 3,
            names = 4,
            expired = 12,
            keptDays = 30,
            unreadable = 2,
        )
    private val some = TransferUiState(items = 42)
    private val exporting = some.copy(question = Question.Export(LibraryContents(42, 2)))
    private val importing = some.copy(question = Question.Import(everything))

    @Test
    fun ready_light() = shot("light", some)

    @Test
    fun ready_dark() = shot("dark", some, Look(dark = true))

    @Test
    fun empty() = shot("empty_dark", TransferUiState(items = 0), Look(dark = true))

    @Test
    fun export_light() = shot("export_light", exporting)

    @Test
    fun export_dark() = shot("export_dark", exporting, Look(dark = true))

    @Test
    fun import_light() = shot("import_light", importing)

    @Test
    fun import_dark() = shot("import_dark", importing, Look(dark = true))

    @Test
    fun working_light() = shot("importing_light", some.copy(doing = Doing.IMPORTING))

    @Test
    fun working_dark() = shot("exporting_dark", some.copy(doing = Doing.EXPORTING), Look(dark = true))

    @Test
    fun notOurs_light() = shot("notOurs_light", some.copy(problem = Problem.NotOurs))

    @Test
    fun nothing_dark() =
        shot("nothing_dark", some.copy(problem = Problem.NothingToImport(everything)), Look(dark = true))

    @Test
    fun wallpaper() = shot("wallpaper_light", some.copy(problem = Problem.NotChecked), Look(wallpaper = true))

    @Test
    @Config(sdk = [26])
    fun android8() = shot("android8", some)

    @Test
    fun fontScale2() = shot("fontScale2", some.copy(problem = Problem.NotSaved), Look(fontScale = 2f))

    @Test
    fun importFontScale2() = shot("import_fontScale2", importing, Look(fontScale = 2f))

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun small() = shot("small", some)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun importLandscape() = shot("import_landscape", importing)

    @Test
    @Config(qualifiers = "w840dp-h900dp-xhdpi")
    fun tablet() = shot("tablet", some)
}
