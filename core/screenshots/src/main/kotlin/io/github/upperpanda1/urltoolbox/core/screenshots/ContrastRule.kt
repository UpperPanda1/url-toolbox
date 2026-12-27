package io.github.upperpanda1.urltoolbox.core.screenshots

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.ColorUtils
import java.util.Locale

/**
 * WCAG 1.4.3, measured on the picture: the most frequent colour in a text's box is what it stands on, and the pixel
 * that differs most from it is the text, because the soft edges of letters only lie between the two. Of a text in two
 * colours that is the stronger one; the app has none with a paler part.
 */
internal object ContrastRule {
    private const val NORMAL = 4.5
    private const val LARGE = 3.0

    /** What large means there, 18 and 14 points, in Android's sp. */
    private const val LARGE_SP = 24f
    private const val LARGE_BOLD_SP = 18.66f
    private const val OPAQUE = 255

    fun findings(
        root: SemanticsNode,
        picture: Bitmap,
    ): List<String> = texts(root).mapNotNull { finding(it, picture) }

    /** What is switched off may be pale, and half a letter has no contrast. */
    private fun texts(node: SemanticsNode): List<SemanticsNode> =
        if (SemanticsProperties.Disabled in node.config) {
            emptyList()
        } else {
            listOf(node).filter { SemanticsActions.GetTextLayoutResult in it.config && it.isWhole() } +
                node.children.flatMap(::texts)
        }

    private fun finding(
        node: SemanticsNode,
        picture: Bitmap,
    ): String? {
        val layout = layoutOf(node) ?: return null
        val measured = contrast(picture, node.boundsInWindow) ?: return null
        val needed = if (layout.isLarge()) LARGE else NORMAL
        if (measured >= needed) return null
        val numbers = String.format(Locale.ENGLISH, "%.2f : 1, needs %.1f", measured, needed)
        return "Contrast: \"${layout.layoutInput.text}\" is at $numbers"
    }

    private fun layoutOf(node: SemanticsNode): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        node.config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return results.firstOrNull()?.takeIf { it.layoutInput.text.isNotBlank() }
    }

    /** The first letter speaks for a text of several sizes; the app has none. */
    private fun TextLayoutResult.isLarge(): Boolean {
        val style = layoutInput.style
        val size = style.fontSize.value
        return size >= LARGE_SP || (size >= LARGE_BOLD_SP && (style.fontWeight ?: FontWeight.Normal) >= FontWeight.Bold)
    }

    /** Null where nothing of the text shows. */
    private fun contrast(
        picture: Bitmap,
        box: Rect,
    ): Double? {
        val left = box.left.toInt().coerceIn(0, picture.width)
        val top = box.top.toInt().coerceIn(0, picture.height)
        val width = box.right.toInt().coerceIn(0, picture.width) - left
        val height = box.bottom.toInt().coerceIn(0, picture.height) - top
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height).also { picture.getPixels(it, 0, width, left, top, width, height) }
        val counts = pixels.asIterable().groupingBy { ColorUtils.setAlphaComponent(it, OPAQUE) }.eachCount()
        val ground = counts.maxBy { it.value }.key
        return counts.keys.maxOf { ColorUtils.calculateContrast(it, ground) }
    }
}
