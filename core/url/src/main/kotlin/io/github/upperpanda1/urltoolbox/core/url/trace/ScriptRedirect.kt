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
    private val runsByItself = listOf("onload", "onerror")
    private val whitespace = Regex("\\s++")

    /** True for a whole page that sets the location and shows next to nothing. */
    fun sendsOn(html: String): Boolean = !isCutOff(html) && setsLocationUnseen(html)

    /** The same for a page that was cut off: the part that wasn't read may hold everything there is to see. */
    fun mayHideMore(html: String): Boolean = isCutOff(html) && setsLocationUnseen(html)

    private fun isCutOff(html: String) = html.toByteArray().size >= MAX_HTML_CHARS

    private fun setsLocationUnseen(html: String): Boolean {
        val page = HtmlPage.read(html)
        val handlers = page.tags.flatMap { tag -> runsByItself.mapNotNull { tag.attributes[it] } }
        return (page.scripts + handlers).any { setsLocation.containsMatchIn(it) } &&
            page.text
                .replace(whitespace, " ")
                .trim()
                .length <= MAX_VISIBLE_CHARS
    }
}
