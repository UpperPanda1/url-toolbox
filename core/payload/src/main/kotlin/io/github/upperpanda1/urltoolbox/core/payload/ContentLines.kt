package io.github.upperpanda1.urltoolbox.core.payload

/**
 * Reads the content lines of a vCard or iCalendar object: unfolds them (a line break followed by one
 * space or tab is removed, RFC 5545 §3.1, RFC 6350 §3.2), splits `NAME;PARAM=x:value`, and decodes
 * vCard 2.1 quoted-printable values. Names and parameter names are upper-cased (both specs make them
 * case-insensitive); a group prefix such as `item1.` is dropped.
 */
internal object ContentLines {
    /** More lines than this are ignored. */
    const val MAX_LINES = 256

    /** `=XX` in quoted-printable, `%XX` in URIs. */
    internal const val ESCAPE_LENGTH = 3

    class Line(
        val name: String,
        private val params: Map<String, String>,
        private val flags: Set<String>,
        /** The value as written, before TEXT unescaping. */
        val raw: String,
    ) {
        fun param(name: String): String? = params[name]

        fun hasFlag(flag: String): Boolean = flag in flags

        private val quotedPrintable get() =
            hasFlag("QUOTED-PRINTABLE") || param("ENCODING").equals("QUOTED-PRINTABLE", ignoreCase = true)

        private fun decoded(): String = if (quotedPrintable) decodeQuotedPrintable(raw) else raw

        /** The value as TEXT (RFC 5545 §3.3.11): `\\`, `\;`, `\,`, `\n`/`\N` unescaped; `\:` too, leniently. */
        fun text(): String = unescape(decoded())

        /** The value split on unescaped `;` (N, ADR, ORG), each part unescaped. */
        fun components(): List<String> = splitUnescaped(decoded(), ';').map { unescape(it) }
    }

    fun read(text: String): List<Line> {
        val physical = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val logical = mutableListOf<StringBuilder>()
        for (line in physical) {
            val last = logical.lastOrNull()
            when {
                (line.startsWith(' ') || line.startsWith('\t')) && last != null -> last.append(line, 1, line.length)
                last != null &&
                    continuesQuotedPrintable(
                        last,
                    ) -> last.setLength(last.length - 1).also { last.append(line) }
                else -> logical += StringBuilder(line)
            }
            if (logical.size > MAX_LINES) break
        }
        return logical
            .asSequence()
            .mapNotNull { parseLine(it.toString()) }
            .take(MAX_LINES)
            .toList()
    }

    /** vCard 2.1: a quoted-printable value that ends in `=` goes on in the next line. */
    private fun continuesQuotedPrintable(line: StringBuilder): Boolean {
        if (!line.endsWith("=")) return false
        val colon = line.indexOf(":")
        if (colon < 0) return false
        return line.substring(0, colon).uppercase().contains("QUOTED-PRINTABLE")
    }

    private fun parseLine(line: String): Line? {
        val colon = nameEnd(line)
        val head = if (colon > 0) splitParams(line.substring(0, colon)) else emptyList()
        val name =
            head
                .firstOrNull()
                ?.substringAfterLast('.')
                ?.trim()
                ?.uppercase()
                .orEmpty()
        if (name.isEmpty()) return null
        val params = mutableMapOf<String, String>()
        val flags = mutableSetOf<String>()
        for (p in head.drop(1)) {
            val eq = p.indexOf('=')
            if (eq < 0) {
                flags += p.trim().uppercase()
            } else {
                params.putIfAbsent(
                    p.substring(0, eq).trim().uppercase(),
                    p.substring(eq + 1).trim().removeSurrounding("\""),
                )
            }
        }
        return Line(name, params, flags, line.substring(colon + 1))
    }

    /** The first `:` that isn't inside a quoted parameter value. */
    private fun nameEnd(line: String): Int {
        var quoted = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> quoted = !quoted
                ':' -> if (!quoted) return i
            }
        }
        return -1
    }

    private fun splitParams(head: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        for (c in head) {
            when {
                c == '"' -> quoted = !quoted.also { current.append(c) }
                c == ';' && !quoted -> parts += current.toString().also { current.clear() }
                else -> current.append(c)
            }
        }
        parts += current.toString()
        return parts
    }

    internal fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'n', 'N' -> out.append('\n')
                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    /** Splits on [separator] where it isn't escaped with a backslash; escapes are kept for [unescape]. */
    internal fun splitUnescaped(
        value: String,
        separator: Char,
    ): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                c == '\\' && i + 1 < value.length -> current.append(c).append(value[i + 1]).also { i++ }
                c == separator -> parts += current.toString().also { current.clear() }
                else -> current.append(c)
            }
            i++
        }
        parts += current.toString()
        return parts
    }

    /** `=XX` bytes decoded as UTF-8; a broken escape or invalid UTF-8 leaves the value as written. */
    private fun decodeQuotedPrintable(value: String): String {
        val bytes = java.io.ByteArrayOutputStream(value.length)
        var i = 0
        while (i < value.length) {
            if (value[i] == '=') {
                bytes.write(Percent.hexByte(value, i + 1) ?: return value)
                i += ESCAPE_LENGTH
            } else {
                val run = with(Percent) { value.runUntil('=', from = i) }
                bytes.write(run.toByteArray(Charsets.UTF_8))
                i += run.length
            }
        }
        return Utf8.decodeStrict(bytes.toByteArray()) ?: value
    }
}
