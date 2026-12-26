package io.github.upperpanda1.urltoolbox.core.url.trace

/**
 * Reads the attributes of a page's tags the way a browser does (WHATWG HTML, "Tokenization"): a quote only opens a
 * value right after `=`, inside one `<` and `>` are ordinary letters, and of two attributes with one name the first
 * counts. Goes through the page once and never recurses, so a hostile page can't make it slow or run out of stack.
 */
internal object HtmlTags {
    /** The attributes of each `<[name] …>` in [html], names in lower case. A tag that never ends isn't one. */
    fun named(
        name: String,
        html: String,
    ): Sequence<Map<String, String>> =
        sequence {
            var start = html.indexOf("<$name", ignoreCase = true)
            while (start >= 0) {
                val reader = AttributeReader(html, start + 1 + name.length)
                if (reader.atNameEnd) reader.read()?.let { yield(it) }
                start = html.indexOf("<$name", reader.position, ignoreCase = true)
            }
        }
}

private class AttributeReader(
    private val html: String,
    start: Int,
) {
    var position = start
        private set

    /** False in the middle of a longer name (`<metadata>`). */
    val atNameEnd get() = position >= html.length || html[position].let { it.isSpace() || it in "/>" }

    /** The attributes up to the tag's `>`, which is passed; null when the page ends first. */
    fun read(): Map<String, String>? {
        val found = mutableMapOf<String, String>()
        skip { it.isSpace() || it == '/' }
        while (position < html.length && html[position] != '>') {
            // A `=` at the very start belongs to the name.
            val begin = position++
            skip { !it.isSpace() && it !in "/>=" }
            val name = html.substring(begin, position).lowercase()
            skip { it.isSpace() }
            if (position < html.length && html[position] == '=') {
                position++
                found.putIfAbsent(name, value())
            } else {
                found.putIfAbsent(name, "")
            }
            skip { it.isSpace() || it == '/' }
        }
        return found.takeIf { position++ < html.length }
    }

    /** One that isn't closed takes the rest of the page, so the tag never ends. */
    private fun value(): String {
        skip { it.isSpace() }
        val quote = html.getOrNull(position)?.takeIf { it == '"' || it == '\'' }
        if (quote != null) position++
        val begin = position
        skip { if (quote != null) it != quote else !it.isSpace() && it != '>' }
        val value = html.substring(begin, position)
        if (quote != null) position++
        return value
    }

    private inline fun skip(whether: (Char) -> Boolean) {
        while (position < html.length && whether(html[position])) position++
    }

    private fun Char.isSpace() = this == ' ' || this == '\t' || this == '\n' || this == '\r' || this == '\u000C'
}
