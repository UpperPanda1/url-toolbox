package io.github.upperpanda1.urltoolbox.core.url.trace

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Reads a page-level redirect: the `content` of `<meta http-equiv="refresh">` or a `Refresh` header.
 * Follows the WHATWG HTML "shared declarative refresh steps" (M1b plan, fact F6), except when there are several:
 * the standard takes the first, Chromium the one that is due first (measured, 2026-12-26). Never throws.
 */
object RefreshParser {
    private val scheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    /** Where a refresh leads, and after how many seconds; without a [link] the page loads itself again. */
    private class Refresh(
        val seconds: Int,
        val link: String?,
    )

    /**
     * The link [content] refreshes to, resolved against [base]; null when there is no refresh to follow
     * (malformed, no link, which only reloads the page, or a `javascript:` link). A link with a scheme
     * other than http(s) is returned as written, so the tracer can stop on it.
     */
    fun parse(
        content: String,
        base: String,
    ): String? = refresh(content, base)?.link

    /** Where an answer's `Refresh` [header] and the first 64 KB of its [html] send a browser, or null. */
    fun find(
        header: String?,
        html: String?,
        base: String,
    ): String? {
        val page = html?.let { HtmlPage.read(it.take(MAX_HTML_CHARS)) }
        val refreshes = listOfNotNull(header?.let { refresh(it, base) }) + page?.refreshes(base).orEmpty()
        return refreshes.dueFirst()?.link ?: page?.let { behindNoscript(it, base) }
    }

    /** [find] for a page without a header. */
    fun findMetaRefresh(
        html: String,
        base: String,
    ): String? = find(header = null, html, base)

    /**
     * A refresh in `<noscript>` only counts when it leads to another site: that is how t.co names the target, while
     * inside one site it means "turn on JavaScript".
     */
    private fun behindNoscript(
        page: HtmlPage,
        base: String,
    ): String? =
        page.noscripts
            .firstNotNullOfOrNull {
                HtmlPage
                    .read(it)
                    .refreshes(base)
                    .dueFirst()
                    ?.link
            }?.takeUnless { sameSite(it, base) }

    private fun HtmlPage.refreshes(base: String): List<Refresh> =
        tags
            .filter { it.name == "meta" && it.attributes["http-equiv"].equals("refresh", ignoreCase = true) }
            .mapNotNull { tag -> tag.attributes["content"]?.let { refresh(it, base) } }

    /** The shortest wait, and of equal ones the last, which replaces the one before it. */
    private fun List<Refresh>.dueFirst(): Refresh? =
        reduceOrNull { first, next -> if (next.seconds <= first.seconds) next else first }

    /** Steps 2–11 of the algorithm; null for no refresh at all. */
    private fun refresh(
        input: String,
        base: String,
    ): Refresh? {
        val cursor = Cursor(input)
        val seconds = seconds(cursor) ?: return null
        val link = if (cursor.atEnd) "" else linkAfterPrefix(cursor)
        return if (link.isEmpty()) {
            Refresh(seconds, link = null)
        } else {
            resolve(link.asBrowsersReadIt(), base)?.let { Refresh(seconds, it) }
        }
    }

    /** The time and the separator after it; null when either is wrong. */
    @Suppress("ReturnCount") // Mirrors the specification's early returns one for one.
    private fun seconds(cursor: Cursor): Int? {
        cursor.skipWhitespace()
        val time = cursor.collect { it.isAsciiDigit() }
        if (time.isEmpty() && cursor.peek() != '.') return null
        cursor.collect { it.isAsciiDigit() || it == '.' }
        if (!cursor.atEnd) {
            if (cursor.peek() !in ";," && !cursor.peek().isAsciiWhitespace()) return null
            cursor.skipWhitespace()
            if (cursor.peek() in ";,") cursor.advance()
            cursor.skipWhitespace()
        }
        // Too many digits for a number are a very long time.
        return if (time.isEmpty()) 0 else time.toIntOrNull() ?: Int.MAX_VALUE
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
}

/** Without what the URL standard drops first: control characters and spaces around it, tabs and line breaks in it. */
internal fun String.asBrowsersReadIt(): String = trim { it <= ' ' }.filterNot { it == '\t' || it == '\n' || it == '\r' }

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
