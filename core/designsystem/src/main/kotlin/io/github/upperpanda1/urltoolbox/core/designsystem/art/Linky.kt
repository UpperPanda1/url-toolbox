package io.github.upperpanda1.urltoolbox.core.designsystem.art

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.contrastRatio

/**
 * Linky's moods (ui-ux.md §3.6): one per kind of verdict, and sleepy for empty states. Curious is for a link that
 * hides where it goes: the next link of the chain is only dotted.
 */
enum class LinkyPose { Happy, Curious, Wary, Alarmed, Sleepy }

/** Plum Ink, Linky's outline in every theme. */
internal val LinkyInk = Color(0xFF3B2A4F)

/** WCAG 1.4.11: parts of a graphic needed to understand it need 3:1 against what touches them. */
internal const val LINKY_MIN_CONTRAST = 3.0

/**
 * The mascot: a chubby link in the middle of a chain. The small link on its left is where the web link came
 * from, the one on its right where it goes. Decorative, so it has no content description: the verdict word
 * next to it says the same thing.
 *
 * @param pixel the size of one of its pixels: 2 dp on a card (80 × 36 dp), 4 dp in an empty state.
 */
@Composable
fun Linky(
    pose: LinkyPose,
    modifier: Modifier = Modifier,
    pixel: Dp = 2.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val fill = linkyFill(scheme.primaryContainer, scheme.primary)
    val dots = scheme.onSurfaceVariant
    val vector = remember(pose, fill, dots, pixel) { Linky.art(pose).toImageVector(LinkyInk, fill, dots, pixel) }
    Image(rememberVectorPainter(vector), contentDescription = null, modifier = modifier)
}

/**
 * The fill follows the primary colour (ui-ux.md §3.4). The brand container is a light pink in both
 * themes, but a wallpaper scheme's dark container is too dark for the Plum Ink face, so the first
 * candidate that keeps the face readable wins, else the more readable one.
 */
internal fun linkyFill(
    container: Color,
    primary: Color,
): Color =
    listOf(container, primary).firstOrNull { contrastRatio(LinkyInk, it) >= LINKY_MIN_CONTRAST }
        ?: maxOf(container, primary, compareBy { contrastRatio(LinkyInk, it) })

internal object Linky {
    /** The face patches below are drawn over these rows and columns of the body. */
    val faceRows = 5..12
    val faceCols = 14..25

    /** The body between two whole links. */
    val body: List<String> =
        listOf(
            "........................................",
            ".............oooooooooooooo.............",
            "...........ooffffffffffffffoo...........",
            "..........offffffffffffffffffo..........",
            "...oooooooffffffffffffffffffffooooooo...",
            ".ooffffffoffffffffffffffffffffoffffffoo.",
            ".offffffoffffffffffffffffffffffoffffffo.",
            "offooooooffffffffffffffffffffffooooooffo",
            "offo....offffffffffffffffffffffo....offo",
            "offo....offffffffffffffffffffffo....offo",
            "offooooooffffffffffffffffffffffooooooffo",
            ".offffffoffffffffffffffffffffffoffffffo.",
            ".ooffffffoffffffffffffffffffffoffffffoo.",
            "...oooooooffffffffffffffffffffooooooo...",
            "..........offffffffffffffffffo..........",
            "...........ooffffffffffffffoo...........",
            ".............oooooooooooooo.............",
            "........................................",
        )

    /** The body when the next link isn't known: dots where it would be. */
    val openBody: List<String> =
        listOf(
            "........................................",
            ".............oooooooooooooo.............",
            "...........ooffffffffffffffoo...........",
            "..........offffffffffffffffffo..........",
            "...oooooooffffffffffffffffffffo..d......",
            ".ooffffffoffffffffffffffffffffo.....d...",
            ".offffffoffffffffffffffffffffffo........",
            "offooooooffffffffffffffffffffffo......d.",
            "offo....offffffffffffffffffffffo........",
            "offo....offffffffffffffffffffffo........",
            "offooooooffffffffffffffffffffffo......d.",
            ".offffffoffffffffffffffffffffffo........",
            ".ooffffffoffffffffffffffffffffo.....d...",
            "...oooooooffffffffffffffffffffo..d......",
            "..........offffffffffffffffffo..........",
            "...........ooffffffffffffffoo...........",
            ".............oooooooooooooo.............",
            "........................................",
        )

    private val faces: Map<LinkyPose, List<String>> =
        mapOf(
            LinkyPose.Happy to
                listOf(
                    "............",
                    "..oo....oo..",
                    "..oo....oo..",
                    "..oo....oo..",
                    "............",
                    ".o........o.",
                    "..oooooooo..",
                    "............",
                ),
            LinkyPose.Curious to
                listOf(
                    "............",
                    "..oo....oo..",
                    "..oo....oo..",
                    "..oo....oo..",
                    "............",
                    ".....oo.....",
                    ".....oo.....",
                    "............",
                ),
            LinkyPose.Wary to
                listOf(
                    "............",
                    ".ooo....ooo.",
                    "..oo....oo..",
                    "..oo....oo..",
                    "............",
                    "...oooooo...",
                    "............",
                    "............",
                ),
            LinkyPose.Alarmed to
                listOf(
                    "oo........oo",
                    "............",
                    "..oo....oo..",
                    "..oo....oo..",
                    "............",
                    "....oooo....",
                    "....o..o....",
                    "....oooo....",
                ),
            LinkyPose.Sleepy to
                listOf(
                    "............",
                    "............",
                    ".oooo..oooo.",
                    "............",
                    "............",
                    ".....oo.....",
                    "............",
                    "............",
                ),
        )

    private val arts: Map<LinkyPose, PixelArt> = LinkyPose.entries.associateWith { draw(it) }

    fun art(pose: LinkyPose): PixelArt = arts.getValue(pose)

    fun bodyOf(pose: LinkyPose): List<String> = if (pose == LinkyPose.Curious) openBody else body

    private fun draw(pose: LinkyPose): PixelArt {
        val rows = bodyOf(pose).map { it.toCharArray() }
        faces.getValue(pose).forEachIndexed { r, line ->
            line.forEachIndexed { c, mark -> if (mark == INK) rows[faceRows.first + r][faceCols.first + c] = INK }
        }
        return PixelArt("Linky$pose", rows.map(::String))
    }
}
