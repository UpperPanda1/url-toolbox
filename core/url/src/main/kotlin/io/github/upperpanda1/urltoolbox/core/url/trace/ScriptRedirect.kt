package io.github.upperpanda1.urltoolbox.core.url.trace

/**
 * Recognises a page that exists only to send the browser on with a script, as countdown and "redirecting…"
 * pages do. Scripts are never run (SE-3), so the target stays unknown; what matters is not to call such a page
 * the destination. Ordinary pages mention the location too, in a button's handler for example, so a page only
 * counts when it shows almost nothing to read.
 */
internal object ScriptRedirect {
    private const val MAX_VISIBLE_CHARS = 200
    private val setsLocation = Regex("\\blocation(?:\\.href)?\\s*+=(?!=)|\\blocation\\.(?:replace|assign)\\s*+\\(")
    private val tag = Regex("<[^>]*+>")
    private val whitespace = Regex("\\s++")

    fun sendsOn(html: String): Boolean {
        // The rest of a page that was cut off may hold everything there is to read.
        if (html.toByteArray().size >= MAX_HTML_CHARS) return false
        val page = HtmlBlocks.scripts(HtmlBlocks.withoutComments(html))
        if (page.inside.none { setsLocation.containsMatchIn(it) }) return false
        val body =
            HtmlBlocks
                .split(
                    HtmlBlocks.split(page.outside, "<style", "</style>").outside,
                    "<head",
                    "</head>",
                ).outside
        return body
            .replace(tag, " ")
            .replace(whitespace, " ")
            .trim()
            .length <= MAX_VISIBLE_CHARS
    }
}
