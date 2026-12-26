package io.github.upperpanda1.urltoolbox.core.url.trace

/** A start tag; [name] and the attributes' names in lower case. */
internal class HtmlTag(
    val name: String,
    val attributes: Map<String, String>,
)

internal fun HtmlCursor.tagName(): String = takeWhile { !it.isHtmlSpace() && it !in "/>" }.lowercase()

/**
 * The attributes up to the tag's `>`, which is passed; null when the page ends first, because then there is no tag. A
 * quote only opens a value right after `=`, and of two attributes with one name the first counts.
 */
internal fun HtmlCursor.attributes(): Map<String, String>? {
    val found = mutableMapOf<String, String>()
    skipToAttribute()
    while (!atEnd && peek() != '>') {
        // A `=` at the very start belongs to the name.
        val name = take(1) + takeWhile { !it.isHtmlSpace() && it !in "/>=" }
        takeWhile { it.isHtmlSpace() }
        found.putIfAbsent(name.lowercase(), if (peek() == '=') attributeValue() else "")
        skipToAttribute()
    }
    return found.takeIf { take(1).isNotEmpty() }
}

private fun HtmlCursor.skipToAttribute() = takeWhile { it.isHtmlSpace() || it == '/' }

/** One that isn't closed takes the rest of the page, so the tag never ends. */
private fun HtmlCursor.attributeValue(): String {
    take(1)
    takeWhile { it.isHtmlSpace() }
    val quote = peek()?.takeIf { it == '"' || it == '\'' }
    if (quote != null) take(1)
    val value = takeWhile { if (quote != null) it != quote else !it.isHtmlSpace() && it != '>' }
    if (quote != null) take(1)
    return HtmlEntities.decode(value)
}

private fun Char.isHtmlSpace() = this == ' ' || this == '\t' || this == '\n' || this == '\r' || this == '\u000C'
