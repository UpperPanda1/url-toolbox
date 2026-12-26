package io.github.upperpanda1.urltoolbox.core.url.trace

/** At most this much of a page is read (SE-2); a page this long was probably cut off. */
internal const val MAX_HTML_CHARS = 65_536

/** A start tag; [name] and the attributes' names in lower case. */
internal class HtmlTag(
    val name: String,
    val attributes: Map<String, String>,
)

/**
 * What of a page can send a browser on, read from start to end the way a browser does (WHATWG HTML, "Tokenization"), with
 * scripts on. Whether `<meta` is a tag depends on all that comes before it, so searching for it isn't enough. Goes through
 * the page once and never recurses, so a hostile page can't make it slow or run out of stack.
 *
 * It knows no structure: inside `<svg>` a browser reads a title or a style as more page, and this doesn't.
 *
 * @property tags the start tags. Those in a comment, a script, a title, a `<template>` or another tag's attribute aren't any.
 * @property noscripts what stands in each `<noscript>`, which a browser doesn't read.
 * @property text the words between the tags, without those that are never shown.
 */
internal class HtmlPage(
    val tags: List<HtmlTag>,
    val scripts: List<String>,
    val noscripts: List<String>,
    val text: String,
) {
    companion object {
        fun read(html: String): HtmlPage = PageReader(html).read()
    }
}

private class PageReader(
    private val html: String,
) {
    private val tags = mutableListOf<HtmlTag>()
    private val scripts = mutableListOf<String>()
    private val noscripts = mutableListOf<String>()
    private val text = StringBuilder()
    private var position = 0

    /** How many `<template>`s are open. Their content waits for a script to use it. */
    private var templates = 0

    fun read(): HtmlPage {
        while (position < html.length) {
            val start = position
            position = html.indexOf('<', start).orEnd()
            show(start, position)
            if (position < html.length) markup()
        }
        return HtmlPage(tags, scripts, noscripts, text.toString())
    }

    private fun show(
        from: Int,
        to: Int,
    ) {
        if (templates == 0) text.append(html, from, to).append(' ')
    }

    private fun markup() {
        val next = html.getOrNull(position + 1)
        when {
            html.startsWith("<!--", position) -> position = commentEnd()
            next.isLetter() -> startTag()
            next == '/' && html.getOrNull(position + 2).isLetter() -> endTag()
            // A doctype, or what a browser takes for a broken comment.
            next == '!' || next == '?' || next == '/' -> position = after(html.indexOf('>', position), 1)
            else -> show(position, ++position)
        }
    }

    /** `<!-->` and `<!--->` are whole comments. */
    private fun commentEnd(): Int {
        val short = (position + 2..position + 3).firstOrNull { html.startsWith("-->", it) }
        if (short != null) return short + "-->".length
        return commentEnd.find(html, minOf(position + "<!--".length, html.length))?.let { it.range.last + 1 }
            ?: html.length
    }

    private fun startTag() {
        position++
        val name = name()
        val attributes = attributes() ?: return
        if (templates == 0) tags += HtmlTag(name, attributes)
        when (name) {
            "template" -> templates++
            "plaintext" -> position = html.length
            in RAW -> raw(name)
        }
    }

    private fun endTag() {
        position += 2
        if (name() == "template" && templates > 0) templates--
        attributes()
    }

    /** The content of an element in which a browser looks for nothing but its end. */
    private fun raw(name: String) {
        val start = position
        position = if (name == "script") scriptEnd() else rawEnd(name)
        if (templates > 0) return
        if (name == "script") scripts += html.substring(start, position)
        if (name == "noscript") noscripts += html.substring(start, position)
    }

    private fun rawEnd(name: String): Int {
        val end = "</$name"
        return generateSequence(html.indexOf(end, position, ignoreCase = true)) {
            html.indexOf(end, it + end.length, ignoreCase = true)
        }.takeWhile { it >= 0 }.firstOrNull { endsName(it + end.length) } ?: html.length
    }

    /** In a script, `<!--` followed by `<script` hides the next `</script>`: "script data double escaped state". */
    private fun scriptEnd(): Int {
        var escaped = false
        var hidden = false
        var mark = scriptMark.find(html, position)
        while (mark != null) {
            var next = mark.range.last + 1
            when (mark.value.lowercase()) {
                "<!--" -> {
                    escaped = true
                    // Its own hyphens can end it again: `<!-->`.
                    next = mark.range.first + 2
                }
                "-->" -> {
                    escaped = false
                    hidden = false
                }
                "<script" -> hidden = escaped
                else -> if (hidden) hidden = false else return mark.range.first
            }
            mark = scriptMark.find(html, next)
        }
        return html.length
    }

    private fun name(): String {
        val start = position
        while (!endsName(position)) position++
        return html.substring(start, position).lowercase()
    }

    private fun endsName(at: Int) = at >= html.length || html[at].let { it.isSpace() || it == '/' || it == '>' }

    /**
     * The attributes up to the tag's `>`, which is passed; null when the page ends first, because then there is no tag. A
     * quote only opens a value right after `=`, and of two attributes with one name the first counts.
     */
    private fun attributes(): Map<String, String>? {
        val found = mutableMapOf<String, String>()
        skip { it.isSpace() || it == '/' }
        while (position < html.length && html[position] != '>') {
            // A `=` at the very start belongs to the name.
            val start = position++
            skip { !it.isSpace() && it !in "/>=" }
            val name = html.substring(start, position).lowercase()
            skip { it.isSpace() }
            val value = if (html.getOrNull(position) == '=') value() else ""
            found.putIfAbsent(name, value)
            skip { it.isSpace() || it == '/' }
        }
        return found.takeIf { position++ < html.length }
    }

    /** One that isn't closed takes the rest of the page, so the tag never ends. */
    private fun value(): String {
        position++
        skip { it.isSpace() }
        val quote = html.getOrNull(position)?.takeIf { it == '"' || it == '\'' }
        if (quote != null) position++
        val start = minOf(position, html.length)
        skip { if (quote != null) it != quote else !it.isSpace() && it != '>' }
        val value = html.substring(start, maxOf(start, position))
        if (quote != null) position++
        return HtmlEntities.decode(value)
    }

    private inline fun skip(whether: (Char) -> Boolean) {
        while (position < html.length && whether(html[position])) position++
    }

    private fun after(
        found: Int,
        length: Int,
    ) = if (found < 0) html.length else found + length

    private fun Int.orEnd() = if (this < 0) html.length else this

    private fun Char?.isLetter() = this != null && (this in 'a'..'z' || this in 'A'..'Z')

    private fun Char.isSpace() = this == ' ' || this == '\t' || this == '\n' || this == '\r' || this == '\u000C'

    private companion object {
        val RAW =
            setOf("script", "style", "title", "textarea", "noscript", "iframe", "noembed", "noframes", "xmp")
        val commentEnd = Regex("--!?>")
        val scriptMark = Regex("<!--|-->|</?script(?=[ \\t\\n\\r\\f/>])", RegexOption.IGNORE_CASE)
    }
}

/** Character references as far as an address needs them; any other stays as written. */
private object HtmlEntities {
    private val reference = Regex("&(?:#[xX]([0-9a-fA-F]+);?|#([0-9]+);?|([a-zA-Z]+);)")
    private const val HEX_RADIX = 16

    fun decode(text: String): String =
        if ('&' !in text) {
            text
        } else {
            reference.replace(text) { match ->
                val (hex, decimal, name) = match.destructured
                when {
                    hex.isNotEmpty() -> character(hex.toIntOrNull(HEX_RADIX))
                    decimal.isNotEmpty() -> character(decimal.toIntOrNull())
                    else -> NAMED[name]
                } ?: match.value
            }
        }

    private fun character(codePoint: Int?): String? =
        codePoint?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) }

    private val NAMED =
        mapOf(
            "amp" to "&",
            "quot" to "\"",
            "apos" to "'",
            "lt" to "<",
            "gt" to ">",
            "Tab" to "\t",
            "NewLine" to "\n",
            "colon" to ":",
            "sol" to "/",
            "bsol" to "\\",
            "period" to ".",
            "quest" to "?",
            "num" to "#",
            "equals" to "=",
            "commat" to "@",
            "percnt" to "%",
            "semi" to ";",
            "comma" to ",",
            "lowbar" to "_",
        )
}
