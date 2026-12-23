package io.github.upperpanda1.urltoolbox.core.url

/** Finds links in free text, such as a scanned code's payload or a shared message. */
object UrlExtractor {
    private val whitespace = Regex("[\\s\\u00A0\\u2028\\u2029\\u3000]+")
    private val schemePrefix = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val webStart = Regex("https?:[/\\\\]{2}", RegexOption.IGNORE_CASE)
    private const val MARKERS = "*_~`"
    private const val LEADING_WRAPPERS = "(<[{\"'\uFF08\u3010\u300A\u300C\u300E\u201C\u2018" + MARKERS

    /** A link that starts right after one of these is a new link, not part of the one before it. */
    private const val SEPARATORS = ",;|<>()[]{}\"'" + MARKERS

    /** Never part of a link as written: quotes, angle brackets and full-width punctuation. */
    private const val ENDS_LINK =
        "<>\"`\uFF0C\uFF01\uFF1F\uFF1B\uFF1A\u3001\u2026\u201C\u201D\u300A\u300B\u3010\u3011\u300C\u300D\u300E\u300F"
    private const val IDEOGRAPHIC_FULL_STOP = '\u3002'
    private const val TRAILING_PUNCTUATION = ".,;:!?\"'\u2019\u3002"
    private const val OTHER_SCHEME_TRAILING = ".,!?\"'" // keeps ';', which ends WIFI: payloads
    private val closingToOpening = mapOf(')' to '(', ']' to '[', '}' to '{', '>' to '<', '\uFF09' to '\uFF08')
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
                .filter { it > 0 && (word[it - 1] in SEPARATORS || word[it - 1] > LAST_ASCII) }
                .toList()
        return (listOf(0) + starts + word.length).zipWithNext { from, to ->
            // The separator that ends this piece belongs to neither link.
            val end = if (to < word.length && word[to - 1] in SEPARATORS) to - 1 else to
            Segment(word.substring(from, end), marked = from > 0 && word[from - 1] in MARKERS)
        }
    }

    private fun candidate(segment: Segment): String? {
        val core = segment.text.trimStart(::isWrapper)
        val marked = segment.marked || (core.length < segment.text.length && segment.text[0] in MARKERS)
        val other = otherScheme(core)
        return when {
            core.isEmpty() -> null
            other != null ->
                trimTrailing(core, OTHER_SCHEME_TRAILING).takeIf { it.length > other.length + ":".length }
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

    /** The scheme of a link that isn't a web link: one the engine knows, or any written with `://`. */
    private fun otherScheme(text: String): String? =
        scheme(text)?.takeIf {
            it !in WEB_SCHEMES && (it in KNOWN_OTHER_SCHEMES || text.startsWith("://", startIndex = it.length))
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
        return trimTrailing(text.substring(0, endOfLink(text)), punctuation)
    }

    /** Where [text] stops being a link: at the first character that is never written inside one. */
    private fun endOfLink(text: String): Int {
        val authority = (webStart.matchAt(text, 0)?.range?.last ?: -1) + 1
        val pathStart = text.indexOf('/', authority).let { if (it < 0) text.length else it }
        return text.indices.firstOrNull { i ->
            text[i] in ENDS_LINK || (text[i] == IDEOGRAPHIC_FULL_STOP && (i > pathStart || !isDot(text, i)))
        } ?: text.length
    }

    /** Browsers read U+3002 in a host as a dot, so it only ends the link when no Latin name follows. */
    private fun isDot(
        text: String,
        index: Int,
    ): Boolean = text.getOrNull(index + 1)?.let { it <= LAST_ASCII && it.isLetterOrDigit() } == true

    /** Drops trailing [punctuation] and closing brackets that have no opening partner in the link. */
    private fun trimTrailing(
        text: String,
        punctuation: String,
    ): String {
        val surplus =
            closingToOpening.mapValues { (close, open) ->
                text.count { it == close } -
                    text.count { it == open }
            }
        val left = surplus.toMutableMap()
        var end = text.length
        while (end > 0) {
            val last = text[end - 1]
            val unbalanced = (left[last] ?: 0) > 0
            if (last !in punctuation && !unbalanced) break
            if (unbalanced) left[last] = left.getValue(last) - 1
            end--
        }
        return text.substring(0, end)
    }

    private val WEB_SCHEMES = setOf("http", "https")
}
