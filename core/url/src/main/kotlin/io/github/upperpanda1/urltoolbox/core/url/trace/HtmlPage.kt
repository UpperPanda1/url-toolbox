package io.github.upperpanda1.urltoolbox.core.url.trace

/** At most this much of a page is read (SE-2); a page this long was probably cut off. */
internal const val MAX_HTML_CHARS = 65_536

/**
 * What of a page can send a browser on, read from start to end the way a browser does (WHATWG HTML,
 * "Tokenization"), with scripts on. Whether `<meta` is a tag depends on all that comes before it, so searching for
 * it isn't enough. Goes through the page once and never recurses, so a hostile page can't make it slow or run out
 * of stack.
 *
 * It knows no structure: inside `<svg>` a browser reads a title or a style as more page, and this doesn't.
 *
 * @property tags the start tags. What looks like one in a comment, a script, a title, a `<template>` or another
 *   tag's attribute isn't one.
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
    private val cursor = HtmlCursor(html)
    private val tags = mutableListOf<HtmlTag>()
    private val scripts = mutableListOf<String>()
    private val noscripts = mutableListOf<String>()
    private val text = StringBuilder()

    /** How many `<template>`s are open. Their content waits for a script to use it. */
    private var templates = 0

    fun read(): HtmlPage {
        while (!cursor.atEnd) {
            show(cursor.upTo(tagStart))
            if (!cursor.atEnd) markup()
        }
        return HtmlPage(tags, scripts, noscripts, text.toString())
    }

    private fun show(words: String) {
        if (templates == 0) text.append(words).append(' ')
    }

    private fun markup() {
        val next = cursor.peek(1)
        when {
            cursor.at("<!--") -> comment()
            next.isLetter() -> startTag()
            next == '/' && cursor.peek(2).isLetter() -> endTag()
            // A doctype, or what a browser takes for a broken comment.
            next == '!' || next == '?' || next == '/' -> cursor.skipPast(tagEnd)
            else -> show(cursor.take(1))
        }
    }

    /** `<!-->` and `<!--->` are whole comments, so the first end may use the beginning's own hyphens. */
    private fun comment() {
        cursor.take("<!".length)
        when {
            cursor.at("-->") -> cursor.take("-->".length)
            cursor.at("--->") -> cursor.take("--->".length)
            else -> {
                cursor.take("--".length)
                cursor.skipPast(commentEnd)
            }
        }
    }

    private fun startTag() {
        cursor.take(1)
        val name = cursor.tagName()
        val attributes = cursor.attributes() ?: return
        if (templates == 0) tags += HtmlTag(name, attributes)
        when (name) {
            "template" -> templates++
            "plaintext" -> cursor.take(html.length)
            in RAW -> raw(name)
        }
    }

    private fun endTag() {
        cursor.take("</".length)
        if (cursor.tagName() == "template" && templates > 0) templates--
        cursor.attributes()
    }

    /** The content of an element in which a browser looks for nothing but its end. */
    private fun raw(name: String) {
        val content =
            if (name ==
                "script"
            ) {
                cursor.script()
            } else {
                cursor.upTo(Regex("</$name$ENDS_NAME", RegexOption.IGNORE_CASE))
            }
        if (templates > 0) return
        if (name == "script") scripts += content
        if (name == "noscript") noscripts += content
    }

    private fun Char?.isLetter() = this != null && (this in 'a'..'z' || this in 'A'..'Z')

    private companion object {
        val tagStart = Regex("<")
        val tagEnd = Regex(">")
        val commentEnd = Regex("--!?>")
        val RAW =
            setOf("script", "style", "title", "textarea", "noscript", "iframe", "noembed", "noframes", "xmp")
    }
}
