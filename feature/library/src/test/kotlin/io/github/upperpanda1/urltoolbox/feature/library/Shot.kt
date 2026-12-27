package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.screenshots.recordWindows
import org.robolectric.RuntimeEnvironment

/**
 * One picture of [content], with dialogs, which are windows of their own.
 *
 * @property taps what is tapped first, one after the other.
 * @property oneScreen false for the same part several times, one below the other.
 * @property size of the window, as Android's qualifiers have it.
 */
class Shot(
    val dark: Boolean = false,
    val wallpaper: Boolean = false,
    val fontScale: Float = 1f,
    val size: String? = null,
    val taps: List<String> = emptyList(),
    val oneScreen: Boolean = true,
    val content: @Composable () -> Unit,
) {
    fun take(
        compose: ComposeContentTestRule,
        name: String,
    ) {
        size?.let { RuntimeEnvironment.setQualifiers("+$it") }
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent {
            UrlToolboxTheme(darkTheme = dark, dynamicColor = wallpaper) {
                Surface(Modifier.fillMaxSize()) { content() }
            }
        }
        // Without a finger, so that no ripple is in the picture.
        taps.forEach { compose.onNodeWithText(it).performSemanticsAction(SemanticsActions.OnClick) }
        compose.waitForIdle()
        recordWindows("src/test/screenshots/$name.png", oneScreen)
    }

    companion object {
        /** Each in light and in dark, for a parameterized test: name and shot. */
        fun lightAndDark(vararg shots: Pair<String, Shot>): List<Pair<String, Shot>> =
            shots.flatMap { (name, shot) ->
                listOf(
                    "${name}_light" to shot,
                    "${name}_dark" to
                        Shot(dark = true, taps = shot.taps, oneScreen = shot.oneScreen, content = shot.content),
                )
            }
    }
}
