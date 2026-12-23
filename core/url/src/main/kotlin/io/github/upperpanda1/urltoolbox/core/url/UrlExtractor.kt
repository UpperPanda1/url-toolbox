package io.github.upperpanda1.urltoolbox.core.url

/** Finds links in free text, such as a scanned code's payload or a shared message. */
object UrlExtractor {
    private val whitespace = Regex("[\\s\\u00A0\\u2028\\u2029\\u3000]+")
    private val schemePrefix = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val webStart = Regex("https?:[/\\\\]{2}", RegexOption.IGNORE_CASE)
    private const val MARKERS = "*_~`"
    private const val LEADING_WRAPPERS = "(<[{\"'\uFF08\u3010\u300A\u300C\u300E\u201C\u2018" + MARKERS

    /** A link that starts right after one of these is a new link, not part of the one before it. */
    private const val SEPARATORS = ",;|<>()[]{}\"'"

    private const val TRAILING_PUNCTUATION = ".,;:!?\"'\u2019\u3002"
    private const val OTHER_SCHEME_TRAILING = ".,!?\"'" // keeps ';', which ends WIFI: payloads
    private const val LAST_ASCII = '\u007F'

    /** Candidate links in order of appearance, at most [MAX_CANDIDATES], without wrapping punctuation. */
    fun extract(text: String): List<String> =
        text
            .take(MAX_INPUT_CHARS)
            .split(whitespace)
            .asSequence()
            .flatMap(::segments)
            .mapNotNull(::candidate)
            .take(MAX_CANDIDATES)
            .toList()

    /** A piece of a word that can hold one link; [marked] when a Markdown marker stood right before it. */
    private class Segment(
        val text: String,
        val marked: Boolean,
    )

    /**
     * Splits a word where a web link starts after a separator or a non-Latin letter (`a.com,https://b.com`,
     * `\u770Bhttps://b.com`). A link after `/`, `=` or `?` belongs to the link around it.
     */
    private fun segments(word: String): List<Segment> {
        if (otherScheme(word.trimStart(::isWrapper)) != null) return listOf(Segment(word, marked = false))
        val starts =
            webStart
                .findAll(word)
                .map { it.range.first }
                .filter { it > 0 && startsNewLink(word, it) }
                .toList()
        return (listOf(0) + starts + word.length).zipWithNext { from, to ->
            // The separator that ends this piece belongs to neither link.
            val end = if (to < word.length && (word[to - 1] in SEPARATORS || word[to - 1] in MARKERS)) to - 1 else to
            Segment(word.substring(from, end), marked = from > 0 && word[from - 1] in MARKERS)
        }
    }

    /** Markdown's markers also occur inside links (`urldefense.com/v3/__https://…`), so only a leading one counts. */
    private fun startsNewLink(
        word: String,
        index: Int,
    ): Boolean {
        val before = word[index - 1]
        val leadingMarker = before in MARKERS && word.substring(0, index).all { it in MARKERS || isWrapper(it) }
        return before in SEPARATORS || before > LAST_ASCII || leadingMarker
    }

    private fun candidate(segment: Segment): String? {
        val core = segment.text.trimStart(::isWrapper)
        val marked = segment.marked || (core.length < segment.text.length && segment.text[0] in MARKERS)
        val other = otherScheme(core)
        return when {
            core.isEmpty() -> null
            other != null ->
                LinkEnd.trimTrailing(core, OTHER_SCHEME_TRAILING).takeIf { it.length > other.length + ":".length }
            scheme(core) in WEB_SCHEMES -> webLink(core, marked)
            else ->
                schemeLess(core, marked)
                    ?: webStart.find(core)?.let { webLink(core.substring(it.range.first), marked) }
        }
    }

    private fun isWrapper(c: Char) = c <= ' ' || c in LEADING_WRAPPERS

    private fun scheme(text: String): String? =
        schemePrefix
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.lowercase()

    /**
     * The scheme of a link that isn't a web link: one the engine knows, or any written with `://`. In
     * `File:https://…` it is only a word before a web link; `javascript:` and `blob:` really can hold one.
     */
    private fun otherScheme(text: String): String? =
        scheme(text)?.takeIf {
            val isLabel = it !in HOLDS_LINKS && webStart.matchesAt(text, it.length + 1)
            val known = it in KNOWN_OTHER_SCHEMES || text.startsWith("://", startIndex = it.length)
            it !in WEB_SCHEMES && known && !isLabel
        }

    private fun webLink(
        text: String,
        marked: Boolean,
    ): String? = tidy(text, marked).takeIf { it.length > (scheme(it)?.length ?: 0) + "://".length }

    private fun schemeLess(
        text: String,
        marked: Boolean,
    ): String? = tidy(text, marked).takeIf { schemeLessHttpUrl(it) != null }

    private fun tidy(
        text: String,
        marked: Boolean,
    ): String {
        val punctuation = if (marked) TRAILING_PUNCTUATION + MARKERS else TRAILING_PUNCTUATION
        return LinkEnd.trimTrailing(text.substring(0, LinkEnd.of(text)), punctuation)
    }

    private val WEB_SCHEMES = setOf("http", "https")
    private val HOLDS_LINKS = setOf("javascript", "vbscript", "data", "blob", "intent")
}
