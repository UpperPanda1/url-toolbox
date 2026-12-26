package io.github.upperpanda1.urltoolbox.core.url.trace

/** A position in a page that only moves on. */
internal class HtmlCursor(
    private val html: String,
) {
    private var position = 0
    val atEnd get() = position >= html.length

    fun peek(ahead: Int = 0): Char? = html.getOrNull(position + ahead)

    fun at(mark: String): Boolean = html.startsWith(mark, position)

    /** The next [length] characters, or what is left. */
    fun take(length: Int): String = moveTo(minOf(position + length, html.length))

    inline fun takeWhile(whether: (Char) -> Boolean): String {
        var length = 0
        while (peek(length)?.let(whether) == true) length++
        return take(length)
    }

    /** Everything before the next [mark], or all that is left. */
    fun upTo(mark: Regex): String = moveTo(mark.find(html, position)?.range?.first ?: html.length)

    fun skipPast(mark: Regex) {
        moveTo(mark.find(html, position)?.let { it.range.last + 1 } ?: html.length)
    }

    /**
     * The content of a script. In it, `<!--` followed by `<script` hides the next `</script>`: "script data double
     * escaped state".
     */
    fun script(): String {
        var escaped = false
        var hidden = false
        var mark = scriptMark.find(html, position)
        while (mark != null) {
            when (mark.value.lowercase()) {
                "<!--" -> escaped = true
                "-->" -> {
                    escaped = false
                    hidden = false
                }
                "<script" -> hidden = escaped
                else -> if (hidden) hidden = false else return moveTo(mark.range.first)
            }
            // From the third character on, because the hyphens of `<!--` can end it again: `<!-->`.
            mark = scriptMark.find(html, mark.range.first + 2)
        }
        return moveTo(html.length)
    }

    private fun moveTo(target: Int): String = html.substring(position, target).also { position = target }

    private companion object {
        val scriptMark = Regex("<!--|-->|</?script$ENDS_NAME", RegexOption.IGNORE_CASE)
    }
}

/** What has to follow a tag's name, so that `</titles>` doesn't end a title. */
internal const val ENDS_NAME = "(?=[ \\t\\n\\r\\f/>])"
