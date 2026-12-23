package io.github.upperpanda1.urltoolbox.core.url

/** Decides where a link written in running text ends. */
internal object LinkEnd {
    private val scheme = Regex("https?:[/\\\\]{2}", RegexOption.IGNORE_CASE)

    /** Never part of a link as written: quotes, angle brackets and full-width punctuation. */
    private const val ENDS_LINK =
        "<>\"`\uFF0C\uFF01\uFF1F\uFF1B\uFF1A\u3001\u2026\u201C\u201D\u300A\u300B\u3010\u3011\u300C\u300D\u300E\u300F"
    private const val IDEOGRAPHIC_FULL_STOP = '\u3002'
    private val closingToOpening = mapOf(')' to '(', ']' to '[', '}' to '{', '>' to '<', '\uFF09' to '\uFF08')
    private const val LAST_ASCII = '\u007F'

    /** Where [text] stops being a link: at the first character that is never written inside one. */
    fun of(text: String): Int {
        val authority = (scheme.matchAt(text, 0)?.range?.last ?: -1) + 1
        val pathStart = text.indexOf('/', authority).let { if (it < 0) text.length else it }
        return text.indices.firstOrNull { i ->
            text[i] in ENDS_LINK || (text[i] == IDEOGRAPHIC_FULL_STOP && (i > pathStart || !isDot(text, i)))
        } ?: text.length
    }

    /** Browsers read U+3002 in a host as a dot, so it only ends the link when no Latin name follows. */
    private fun isDot(
        text: String,
        index: Int,
    ): Boolean = text.getOrNull(index + 1)?.let { it <= LAST_ASCII && it.isLetterOrDigit() } == true

    /** Drops trailing [punctuation] and closing brackets that have no opening partner in the link. */
    fun trimTrailing(
        text: String,
        punctuation: String,
    ): String {
        val surplus =
            closingToOpening.mapValues { (close, open) ->
                text.count { it == close } -
                    text.count { it == open }
            }
        val left = surplus.toMutableMap()
        var end = text.length
        while (end > 0) {
            val last = text[end - 1]
            val unbalanced = (left[last] ?: 0) > 0
            if (last !in punctuation && !unbalanced) break
            if (unbalanced) left[last] = left.getValue(last) - 1
            end--
        }
        return text.substring(0, end)
    }
}
