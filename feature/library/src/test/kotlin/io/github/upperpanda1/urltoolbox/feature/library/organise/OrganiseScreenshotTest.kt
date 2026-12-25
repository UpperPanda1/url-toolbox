package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import io.github.upperpanda1.urltoolbox.feature.library.item
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One picture a run, because a dialog is a window of its own and only one can be on the screen. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class OrganiseScreenshotTest(
    private val name: String,
    private val shot: Shot,
) {
    class Shot(
        val dark: Boolean = false,
        val wallpaper: Boolean = false,
        val fontScale: Float = 1f,
        val size: String? = null,
        val content: @Composable () -> Unit,
    )

    @get:Rule
    val compose = createComposeRule()

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun picture() {
        shot.size?.let { RuntimeEnvironment.setQualifiers("+$it") }
        RuntimeEnvironment.setFontScale(shot.fontScale)
        compose.setContent {
            UrlToolboxTheme(darkTheme = shot.dark, dynamicColor = shot.wallpaper) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(Spacing.l)) { shot.content() }
                }
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/organise_$name.png")
    }

    companion object {
        private val work = Folder(1, "Work")
        private val folders =
            listOf(Folder(3, "Home"), work, Folder(2, "Events", work), Folder(4, "ভ্রমণ")).map { FolderInfo(it, 2, 0) }
        private val tags =
            listOf("guests", "recipes", "to check", "wifi").mapIndexed {
                i,
                n,
                ->
                TagInfo(Tag(i + 1L, n), 1)
            }
        private val bare = item("https://www.example.org/lemon")
        private val full =
            bare.copy(
                title = "Office Wi-Fi",
                labelColor = LabelColor.BLUE,
                folder = Folder(2, "Events", work),
                tags = listOf(tags[0].tag, tags[3].tag),
            )
        private val draft = TagsDraft.of(tags, mapOf(1L to 3, 2L to 1), 3).typing("lunch,").copy(typed = "me")

        private val card: @Composable (OrganiseState, Boolean) -> Unit = { state, open ->
            OrganiseContent(
                state,
                {},
                open,
            )
        }
        private val label = @Composable { LabelDialog("Office Wi-Fi", LabelColor.BLUE, { _, _ -> }, {}) }
        private val folder = @Composable { FolderDialog(folders, setOf(2L), {}, {}, {}) }
        private val tagging = @Composable { TagsDialog(draft, { _, _ -> }, {}) }
        private val taken =
            @Composable {
                NameDialog(
                    "New folder",
                    "work",
                    listOf("Work"),
                    "There is already a folder with that name.",
                    {},
                    {},
                )
            }

        /** Every card one under the other, folded and open. */
        private val cards =
            @Composable {
                Column(
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement
                            .spacedBy(Spacing.l),
                ) {
                    card(OrganiseState(bare), false)
                    card(OrganiseState(bare, goesAfterDays = 30), false)
                    card(OrganiseState(full), false)
                    card(OrganiseState(bare, failed = true), true)
                    card(OrganiseState(full), true)
                }
            }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots(): List<Array<Any>> =
            listOf("cards" to cards, "label" to label, "folder" to folder, "tags" to tagging, "taken" to taken)
                .flatMap { (name, content) ->
                    listOf(
                        "${name}_light" to Shot(content = content),
                        "${name}_dark" to Shot(dark = true, content = content),
                    )
                }.plus(
                    listOf(
                        "cards_wallpaper_dark" to Shot(dark = true, wallpaper = true, content = cards),
                        "cards_fontScale2" to Shot(fontScale = 2f, content = { card(OrganiseState(full), true) }),
                        "label_fontScale2" to Shot(fontScale = 2f, content = label),
                        "tags_small" to Shot(size = "w360dp-h560dp", content = tagging),
                        "label_landscape" to Shot(size = "w800dp-h360dp-land", content = label),
                    ),
                ).map { (name, shot) -> arrayOf(name, shot) }
    }
}
