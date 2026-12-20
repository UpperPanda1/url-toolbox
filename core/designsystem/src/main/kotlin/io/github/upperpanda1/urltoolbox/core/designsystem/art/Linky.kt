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

/** Linky's moods (ui-ux.md §3.4): one per verdict, and sleepy for empty states. */
enum class LinkyPose { Happy, Squint, Alarmed, Sleepy }

/** Plum Ink, Linky's outline in every theme. */
internal val LinkyInk = Color(0xFF3B2A4F)

/** WCAG 1.4.11: parts of a graphic needed to understand it need 3:1 against what touches them. */
internal const val LINKY_MIN_CONTRAST = 3.0

/**
 * The mascot: a round chain-link creature with a second link hooked behind it. Decorative, so it has
 * no content description: the verdict word next to it says the same thing.
 */
@Composable
fun Linky(
    pose: LinkyPose,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val fill = linkyFill(scheme.primaryContainer, scheme.primary)
    val vector = remember(pose, fill, size) { Linky.art(pose).toImageVector(LinkyInk, fill, size) }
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
    val faceRows = 9..19
    val faceCols = 5..13

    val body: List<String> =
        listOf(
            "...............oooooo...",
            ".............ooffffffoo.",
            ".............offooooffo.",
            "............offo....offo",
            "............ofo......ofo",
            "............ofo......ofo",
            "............ofo......ofo",
            ".....oooooooooo......ofo",
            "...oofffffffffoo.....ofo",
            "..offfffffffffffo....ofo",
            "..offfffffffffffo....ofo",
            ".offfffffffffffffo...ofo",
            ".offfffffffffffffo...ofo",
            ".offfffffffffffffo..offo",
            ".offfffffffffffffoooffo.",
            ".offfffffffffffffofffoo.",
            ".offfffffffffffffoooo...",
            ".offfffffffffffffo......",
            "..offfffffffffffo.......",
            "..offfffffffffffo.......",
            "...oofffffffffoo........",
            ".....ooooooooo..........",
            "........................",
            "........................",
        )

    /** Each face: `o` puts ink on the body's fill; `.` leaves the body as it is. */
    private val faces: Map<LinkyPose, List<String>> =
        mapOf(
            LinkyPose.Happy to
                listOf(
                    ".........",
                    ".........",
                    ".oo...oo.",
                    ".oo...oo.",
                    ".oo...oo.",
                    ".........",
                    ".........",
                    ".o.....o.",
                    "..ooooo..",
                    ".........",
                    ".........",
                ),
            LinkyPose.Squint to
                listOf(
                    ".........",
                    ".........",
                    "o.......o",
                    ".oo...oo.",
                    "o.......o",
                    ".........",
                    ".........",
                    "..o.o.o..",
                    ".o.o.o.o.",
                    ".........",
                    ".........",
                ),
            LinkyPose.Alarmed to
                listOf(
                    "oo.....oo",
                    ".........",
                    ".oo...oo.",
                    ".oo...oo.",
                    ".oo...oo.",
                    ".oo...oo.",
                    ".........",
                    "...ooo...",
                    "..o...o..",
                    "..o...o..",
                    "...ooo...",
                ),
            LinkyPose.Sleepy to
                listOf(
                    ".........",
                    ".........",
                    ".........",
                    "oooo.oooo",
                    ".........",
                    ".........",
                    ".........",
                    ".........",
                    "...ooo...",
                    ".........",
                    ".........",
                ),
        )

    private val arts: Map<LinkyPose, PixelArt> = LinkyPose.entries.associateWith { draw(it) }

    fun art(pose: LinkyPose): PixelArt = arts.getValue(pose)

    private fun draw(pose: LinkyPose): PixelArt {
        val face = faces.getValue(pose)
        require(face.size == faceRows.count() && face.all { it.length == faceCols.count() }) {
            "$pose: face must be ${faceRows.count()} × ${faceCols.count()}"
        }
        require(face.all { line -> line.all { it == INK || it == '.' } }) { "$pose: face may only use 'o' and '.'" }
        val rows = body.map { it.toCharArray() }
        face.forEachIndexed { r, line ->
            line.forEachIndexed { c, mark ->
                if (mark == INK) {
                    val row = rows[faceRows.first + r]
                    val col = faceCols.first + c
                    require(row[col] == FILL) { "$pose: face mark at ($r, $c) is off the body's fill" }
                    row[col] = INK
                }
            }
        }
        return PixelArt("Linky$pose", rows.map(::String))
    }
}
