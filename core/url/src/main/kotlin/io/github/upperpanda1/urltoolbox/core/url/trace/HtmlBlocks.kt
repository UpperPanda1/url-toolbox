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

        /**
         * A page without its comments, split at its scripts. Read in one go, because whichever begins first decides:
         * a comment's mark in a script is part of the script, and a script in a comment is part of the comment.
         */
        fun scripts(html: String): HtmlBlocks {
            val outside = StringBuilder()
            val inside = mutableListOf<String>()
            var position = 0
            var comment = -1
            var script = -1

            fun next(
                mark: String,
                last: Int,
            ) = if (last >= position) last else html.indexOf(mark, position, ignoreCase = true).orEnd(html)
            while (position < html.length) {
                comment = next("<!--", comment)
                script = next("<script", script)
                val start = minOf(comment, script)
                outside.append(html, position, start).append(' ')
                position =
                    if (start == comment) {
                        // From the mark's own hyphens on: `<!-->` is a whole comment.
                        (html.indexOf("-->", start + 2) + "-->".length).takeIf { it > start + 2 }.orEnd(html)
                    } else {
                        val end = html.indexOf("</script>", start, ignoreCase = true).orEnd(html)
                        inside += html.substring(start + "<script".length, end)
                        minOf(end + "</script>".length, html.length)
                    }
            }
            return HtmlBlocks(outside.toString(), inside)
        }

        private fun Int?.orEnd(html: String): Int = this?.takeIf { it >= 0 } ?: html.length
    }
}
