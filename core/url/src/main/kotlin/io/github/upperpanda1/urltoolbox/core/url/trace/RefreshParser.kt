package io.github.upperpanda1.urltoolbox.core.url.trace

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Reads a page-level redirect: the `content` of `<meta http-equiv="refresh">` or a `Refresh` header.
 * Follows the WHATWG HTML "shared declarative refresh steps" (M1b plan, fact F6). Never throws.
 */
object RefreshParser {
    private val metaStart = Regex("<meta\\b", RegexOption.IGNORE_CASE)

    // A name starts only where no name letter precedes it, and its letters are taken possessively, so
    // a long name without "=" is scanned once instead of once per letter (linear, not quadratic).
    private val attribute = Regex("(?<![a-zA-Z-])([a-zA-Z-]++)\\s*+=\\s*+(?:\"([^\"]*+)\"|'([^']*+)'|([^\\s\"'>]++))")
    private val scheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    /**
     * The link [content] refreshes to, resolved against [base]; null when there is no refresh to follow
     * (malformed, no link, which only reloads the page, or a `javascript:` link). A link with a scheme
     * other than http(s) is returned as written, so the tracer can stop on it.
     */
    fun parse(
        content: String,
        base: String,
    ): String? = urlPart(content)?.let { resolve(it, base) }

    /**
     * The link of the first `<meta http-equiv="refresh">` in the first 64 KB of [html], or null. One in a
     * comment or a script isn't part of the page. One in `<noscript>` only counts when it leads to another
     * site: that is how t.co names the target, while inside one site it means "turn on JavaScript".
     */
    fun findMetaRefresh(
        html: String,
        base: String,
    ): String? {
        val page = HtmlBlocks.scripts(HtmlBlocks.withoutComments(html.take(MAX_HTML_CHARS))).outside
        val parts = HtmlBlocks.split(page, "<noscript", "</noscript>")
        return firstRefresh(parts.outside, base)
            ?: parts.inside.firstNotNullOfOrNull { firstRefresh(it, base) }?.takeUnless { sameSite(it, base) }
    }

    private fun firstRefresh(
        html: String,
        base: String,
    ): String? {
        for (tag in metaTags(html)) {
            val attributes = mutableMapOf<String, String>()
            for (match in attribute.findAll(tag)) {
                val value = match.groupValues.drop(2).firstOrNull { it.isNotEmpty() } ?: ""
                // Of two with the same name, a browser takes the first.
                attributes.putIfAbsent(match.groupValues[1].lowercase(), value)
            }
            if (attributes["http-equiv"]?.trim().equals("refresh", ignoreCase = true)) {
                return attributes["content"]?.let { parse(decodeEntities(it), base) }
            }
        }
        return null
    }

    private fun metaTags(html: String): Sequence<String> =
        metaStart.findAll(html).mapNotNull { start ->
            tagEnd(html, start.range.last + 1)?.let { html.substring(start.range.first, it) }
        }

    /**
     * Where the tag ends; null when another `<` comes first. A `>` in quotes doesn't end it, and a quote that isn't
     * closed is a letter like any other. By hand, as a pattern for this can run out of stack on a long tag.
     */
    private fun tagEnd(
        html: String,
        from: Int,
    ): Int? {
        var at = from
        while (at < html.length && html[at] != '<' && html[at] != '>') {
            val c = html[at]
            if (c == '"' || c == '\'') {
                val close = html.indexOfAny(charArrayOf(c, '<'), at + 1)
                if (close >= 0 && html[close] == c) at = close
            }
            at++
        }
        return (at + 1).takeIf { at < html.length && html[at] == '>' }
    }

    /** Steps 2–11 of the algorithm: the part of [input] that is the link, or null. */
    @Suppress("ReturnCount") // Mirrors the specification's early returns one for one.
    private fun urlPart(input: String): String? {
        val cursor = Cursor(input)
        cursor.skipWhitespace()
        val time = cursor.collect { it.isAsciiDigit() }
        if (time.isEmpty() && cursor.peek() != '.') return null
        cursor.collect { it.isAsciiDigit() || it == '.' }
        if (!cursor.atEnd) {
            if (cursor.peek() != ';' && cursor.peek() != ',' && !cursor.peek().isAsciiWhitespace()) return null
            cursor.skipWhitespace()
            if (cursor.peek() == ';' || cursor.peek() == ',') cursor.advance()
            cursor.skipWhitespace()
        }
        if (cursor.atEnd) return null
        return linkAfterPrefix(cursor)
    }

    /**
     * The optional `URL=` prefix and quotes. When the prefix breaks off after its first letter, the
     * specification parses the whole remainder as the link ("jump to parse").
     */
    @Suppress("ReturnCount") // The specification's jumps, one return each.
    private fun linkAfterPrefix(cursor: Cursor): String {
        val remainder = cursor.rest()
        if (cursor.advanceIf('u', 'U')) {
            if (!cursor.advanceIf('r', 'R') || !cursor.advanceIf('l', 'L')) return remainder
            cursor.skipWhitespace()
            if (!cursor.advanceIf('=', '=')) return remainder
            cursor.skipWhitespace()
        }
        val quote = cursor.peek().takeIf { it == '\'' || it == '"' }
        if (quote != null) cursor.advance()
        val link = cursor.rest()
        return if (quote != null) link.substringBefore(quote) else link
    }

    private fun resolve(
        link: String,
        base: String,
    ): String? {
        val found =
            scheme
                .find(link)
                ?.value
                ?.dropLast(1)
                ?.lowercase()
        return when {
            found == "javascript" -> null
            found != null && found != "http" && found != "https" -> link
            else -> base.toHttpUrlOrNull()?.resolve(link)?.toString()
        }
    }

    private fun decodeEntities(text: String): String =
        Regex("&(#x[0-9a-fA-F]+|#[0-9]+|amp|quot|apos|lt|gt);").replace(text) { match ->
            val name = match.groupValues[1]
            when {
                name.startsWith("#x") -> codePointText(name.drop(2).toIntOrNull(HEX_RADIX), match.value)
                name.startsWith("#") -> codePointText(name.drop(1).toIntOrNull(), match.value)
                else -> NAMED_ENTITIES.getValue(name)
            }
        }

    private fun codePointText(
        codePoint: Int?,
        original: String,
    ): String =
        if (codePoint != null &&
            Character.isValidCodePoint(codePoint)
        ) {
            String(Character.toChars(codePoint))
        } else {
            original
        }

    private val NAMED_ENTITIES = mapOf("amp" to "&", "quot" to "\"", "apos" to "'", "lt" to "<", "gt" to ">")
    private const val HEX_RADIX = 16
}

/** A position in a string, as the specification's "position" variable. */
private class Cursor(
    val input: String,
) {
    var position = 0
        private set
    val atEnd get() = position >= input.length

    fun peek(): Char = if (atEnd) '\u0000' else input[position]

    fun advance() {
        position++
    }

    fun advanceIf(
        lower: Char,
        upper: Char,
    ): Boolean = (peek() == lower || peek() == upper).also { if (it) advance() }

    fun skipWhitespace() {
        while (!atEnd && peek().isAsciiWhitespace()) advance()
    }

    fun collect(accept: (Char) -> Boolean): String {
        val start = position
        while (!atEnd && accept(peek())) advance()
        return input.substring(start, position)
    }

    fun rest(): String = input.substring(position)
}

private fun Char.isAsciiDigit() = this in '0'..'9'

/** ASCII whitespace as the WHATWG Infra standard defines it: tab, LF, FF, CR and space. */
private fun Char.isAsciiWhitespace() = this == '\t' || this == '\n' || this == '\u000C' || this == '\r' || this == ' '
