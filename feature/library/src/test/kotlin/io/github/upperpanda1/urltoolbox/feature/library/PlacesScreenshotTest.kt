package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class PlacesScreenshotTest(
    private val name: String,
    private val shot: Shot,
) {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    fun picture() = shot.take(compose, "library_$name")

    companion object {
        private val now = Instant.parse("2026-12-23T15:00:00Z")
        private val work = Folder(1, "Work")
        private val events = Folder(2, "Events", work)
        private val folders =
            listOf(
                FolderInfo(Folder(3, "Home"), 8, 0),
                FolderInfo(Folder(4, "Trips"), 0, 3),
                FolderInfo(work, 2, 1),
                FolderInfo(events, 5, 0),
                FolderInfo(Folder(5, "ভ্রমণ"), 1, 0),
            )
        private val tags =
            listOf("guests", "recipes", "to check", "wifi").mapIndexed {
                i,
                n,
                ->
                TagInfo(Tag(i + 1L, n), i)
            }
        private val items =
            listOf(
                item("WIFI:S:Pixel-5G;T:WPA;P:secret;;", ContentType.WIFI, now.minusSeconds(2_000))
                    .copy(title = "Office Wi-Fi", labelColor = LabelColor.BLUE),
                item("https://www.example.org/menu", ContentType.URL, now.minusSeconds(90_000)),
            )
        private val base =
            LibraryUiState(
                ready = true,
                folders = folders,
                unsorted = 34,
                tags = tags,
                days = historyDays(items, now, ZoneOffset.UTC),
                kinds = setOf(ItemKind.SCAN),
            )
        private val found =
            listOf(
                item("https://www.example.org/spring-recipes/lemon", ContentType.URL, now.minusSeconds(2_000)),
                item(
                    "Table 12, order at the bar",
                    at = now.minusSeconds(3_000),
                ).copy(tags = listOf(Tag(9, "lemonade"))),
                item("MECARD:N:Lima,Ana;ORG:Lemon Bakery;;", ContentType.CONTACT, now.minusSeconds(90_000)),
            )
        private val searching =
            base.copy(
                typed = "lemon",
                answers = "lemon",
                kinds = ItemKind.entries.toSet(),
                days = historyDays(found, now, ZoneOffset.UTC, "lemon"),
            )
        private val inFolder = base.copy(word = LibraryWord.FOLDERS, opened = OpenPlace.OfFolder(work))

        private fun screen(state: LibraryUiState): @Composable () -> Unit =
            { LibraryScreen(state, {}, {}, {}, ResultNavigation({ true }, {}, {}, {})) }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots(): List<Array<Any>> =
            Shot
                .lightAndDark(
                    "all" to Shot(content = screen(base)),
                    "search" to Shot(content = screen(searching)),
                    "not_found" to Shot(content = screen(searching.copy(days = emptyList()))),
                    "kind_open" to
                        Shot(
                            taps = listOf("Show"),
                            content = screen(base.copy(kind = ItemKind.SCAN, kinds = ItemKind.entries.toSet())),
                        ),
                    "selecting" to
                        Shot(
                            content =
                                screen(
                                    base.copy(selected = setOf(items[0].id), kinds = ItemKind.entries.toSet()),
                                ),
                        ),
                    "folders" to Shot(content = screen(base.copy(word = LibraryWord.FOLDERS))),
                    "tags" to Shot(content = screen(base.copy(word = LibraryWord.TAGS))),
                    "folder" to Shot(content = screen(inFolder)),
                    "folder_delete" to
                        Shot(taps = listOf("Delete"), content = screen(inFolder.copy(keepDays = 30))),
                    "subfolder_empty" to
                        Shot(content = screen(inFolder.copy(opened = OpenPlace.OfFolder(events), days = emptyList()))),
                    "tag" to
                        Shot(
                            content = screen(base.copy(word = LibraryWord.TAGS, opened = OpenPlace.OfTag(tags[3].tag))),
                        ),
                    "no_folders" to
                        Shot(content = screen(base.copy(word = LibraryWord.FOLDERS, folders = emptyList()))),
                    "no_tags" to Shot(content = screen(base.copy(word = LibraryWord.TAGS, tags = emptyList()))),
                ).plus(
                    listOf(
                        "folders_wallpaper_dark" to
                            Shot(
                                dark = true,
                                wallpaper = true,
                                content = screen(base.copy(word = LibraryWord.FOLDERS)),
                            ),
                        "folder_fontScale2" to Shot(fontScale = 2f, size = "w360dp-h800dp", content = screen(inFolder)),
                        "selecting_fontScale2" to
                            Shot(
                                fontScale = 2f,
                                size = "w360dp-h640dp",
                                content = screen(base.copy(selected = items.map { it.id }.toSet())),
                            ),
                        "selecting_tablet" to
                            Shot(size = "w840dp-h700dp", content = screen(base.copy(selected = setOf(items[1].id)))),
                        "folder_tablet" to Shot(size = "w840dp-h700dp", content = screen(inFolder)),
                    ),
                ).map { (name, shot) -> arrayOf(name, shot) }
    }
}
