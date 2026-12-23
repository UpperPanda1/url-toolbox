package io.github.upperpanda1.urltoolbox.core.url.trace

/** At most this much of a page is read (SE-2); a page this long was probably cut off. */
internal const val MAX_HTML_CHARS = 65_536

/**
 * A page split at every [open]…[close] block, ignoring case: the text [outside] the blocks and what was
 * [inside]. A block that never closes runs to the end, as in a browser. Plain searching instead of a regular
 * expression, so a page made of thousands of openings can't make it slow.
 */
internal class HtmlBlocks private constructor(
    val outside: String,
    val inside: List<String>,
) {
    companion object {
        fun split(
            html: String,
            open: String,
            close: String,
        ): HtmlBlocks {
            val outside = StringBuilder()
            val inside = mutableListOf<String>()
            var position = 0
            while (true) {
                val start = html.indexOf(open, position, ignoreCase = true)
                if (start < 0) break
                outside.append(html, position, start).append(' ')
                val end = html.indexOf(close, start + open.length, ignoreCase = true)
                inside += html.substring(start + open.length, if (end < 0) html.length else end)
                position = if (end < 0) html.length else end + close.length
            }
            outside.append(html, position, html.length)
            return HtmlBlocks(outside.toString(), inside)
        }

        fun withoutComments(html: String): String = split(html, "<!--", "-->").outside

        fun scripts(html: String): HtmlBlocks = split(html, "<script", "</script>")
    }
}
