package io.github.upperpanda1.urltoolbox.core.screenshots

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp

/**
 * Something to tap or to type in, as a screen reader gets it.
 *
 * @property touch what answers to a finger: at least 48 dp each way, also where less is drawn.
 * @property whole false where a part is scrolled out of sight.
 * @property within the controls it lies in, as a button does in a row that opens.
 */
internal class Control(
    val name: String,
    val kind: String,
    val touch: Rect,
    val whole: Boolean,
    val within: List<Control>,
) {
    companion object {
        /** @param root of the merged tree: a button and the word in it are one. */
        fun allIn(
            root: SemanticsNode,
            within: List<Control> = emptyList(),
        ): List<Control> {
            val control = of(root, within)
            val around = within + listOfNotNull(control)
            return listOfNotNull(control) + root.children.flatMap { allIn(it, around) }
        }

        private fun of(
            node: SemanticsNode,
            within: List<Control>,
        ): Control? {
            val config = node.config
            val field = SemanticsActions.SetText in config
            if (!field && SemanticsActions.OnClick !in config) return null
            val words =
                config.getOrNull(SemanticsProperties.ContentDescription)
                    ?: config.getOrNull(SemanticsProperties.Text).orEmpty()
            val kind = if (field) "field" else config.getOrNull(SemanticsProperties.Role).toString()
            return Control(words.joinToString(), kind, node.touchBoundsInRoot, node.isWhole(), within)
        }
    }
}

/** Whether all of it shows. What is half scrolled away says nothing about the screen: a finger scrolls first. */
internal fun SemanticsNode.isWhole(): Boolean {
    val shown = boundsInRoot
    return shown.width >= size.width - 1 && shown.height >= size.height - 1
}

/**
 * Two controls of one kind that a screen reader calls the same can't be told apart by ear. A tab and a field may
 * share a name: the reader says which is which.
 */
internal object SameNameRule {
    fun findings(controls: List<Control>): List<String> =
        controls
            .filter { it.name.isNotEmpty() }
            .groupingBy { it.name to it.kind }
            .eachCount()
            .filter { it.value > 1 }
            .map { (control, count) -> "Same name: $count of kind ${control.second} are called \"${control.first}\"" }
}

/**
 * Compose gives every control at least 48 dp to the touch, however small it is, and says so to the framework, which
 * then finds nothing. What is left to go wrong is that two of those areas lie on each other, so that neither has its
 * 48 dp.
 *
 * What fills the whole window is what closes a sheet or dialog: everything stands on it and takes nothing away.
 */
internal object TouchRule {
    private val ALLOWED = 1.dp

    fun findings(
        controls: List<Control>,
        window: Size,
        density: Float,
    ): List<String> {
        val whole = controls.filter { it.whole && it.touch.size != window }
        return whole.flatMapIndexed { index, one ->
            whole
                .drop(index + 1)
                .filter { one !in it.within && it.touch.overlap(one.touch) > ALLOWED.value * density }
                .map { "Touch: \"${one.name}\" and \"${it.name}\" lie on each other, ${one.touch} and ${it.touch}" }
        }
    }

    /** By how much, on the side where it is less. */
    private fun Rect.overlap(other: Rect): Float = intersect(other).run { minOf(width, height) }
}
