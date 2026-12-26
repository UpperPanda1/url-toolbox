package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every state in ui-build-plan.md §10.4. The keys are made up. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-xhdpi")
class KeysScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val none = KeyOwner.entries.associateWith { KeyState.None }
    private val some = none + (KeyOwner.T_LY to KeyState.Saved) + (KeyOwner.TINYURL to KeyState.Unreadable)

    private class Look(
        val dark: Boolean = false,
        val wallpaper: Boolean = false,
        val fontScale: Float = 1f,
    )

    private fun shot(
        name: String,
        state: KeysUiState,
        look: Look = Look(),
        then: () -> Unit = {},
    ) {
        // Unlike Compose's own override, this reaches the dialogs, too.
        RuntimeEnvironment.setFontScale(look.fontScale)
        compose.setContent {
            UrlToolboxTheme(
                darkTheme = look.dark,
                dynamicColor = look.wallpaper,
            ) { KeysScreen(state, {}, {}, { true }) }
        }
        then()
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png")
    }

    private fun adding(
        typed: String = "",
        failed: Boolean = false,
    ) = KeysUiState(none, KeysDialog.Add(KeyOwner.T_LY, typed, failed))

    @Test
    fun none_light() = shot("keys_none_light", KeysUiState(none))

    @Test
    fun none_dark() = shot("keys_none_dark", KeysUiState(none), Look(dark = true))

    @Test
    fun some_light() = shot("keys_some_light", KeysUiState(some))

    @Test
    fun some_dark() = shot("keys_some_dark", KeysUiState(some), Look(dark = true))

    @Test
    fun add_light() = shot("keys_add_light", adding())

    @Test
    fun add_dark() = shot("keys_add_dark", adding("made-up-key-1"), Look(dark = true))

    @Test
    fun addShown_light() =
        shot("keys_add_shown_light", adding("made-up-key-1")) {
            // Not a click: the ripple would be in the picture, and differs from run to run.
            compose.onNodeWithContentDescription("Show Key").performSemanticsAction(SemanticsActions.OnClick)
        }

    @Test
    fun addWrong_light() = shot("keys_add_wrong_light", adding("made up key"))

    @Test
    fun addFailed_light() = shot("keys_add_failed_light", adding("made-up-key-1", failed = true))

    @Test
    fun remove_light() = shot("keys_remove_light", KeysUiState(some, KeysDialog.Remove(KeyOwner.T_LY)))

    @Test
    fun wallpaper_dark() = shot("keys_wallpaper_dark", KeysUiState(some), Look(dark = true, wallpaper = true))

    @Test
    @Config(sdk = [26])
    fun android8() = shot("keys_android8", KeysUiState(some))

    @Test
    fun fontScale2() = shot("keys_fontScale2", KeysUiState(some), Look(fontScale = 2f))

    @Test
    fun addFontScale2() = shot("keys_add_fontScale2", adding("made up key"), Look(fontScale = 2f))

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun small() = shot("keys_small", KeysUiState(none))

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun addLandscape() = shot("keys_add_landscape", adding("made-up-key-1"))

    @Test
    @Config(qualifiers = "w840dp-h900dp-xhdpi")
    fun tablet() = shot("keys_tablet", KeysUiState(some))
}
