package io.github.upperpanda1.urltoolbox.core.url

/** Finds links in free text, such as a scanned code's payload or a shared message. */
object UrlExtractor {
    private val schemePrefix = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private const val LEADING_WRAPPERS = "(<[{\"'"
    private const val TRAILING_PUNCTUATION = ".,;:!?\"'"
    private const val OTHER_SCHEME_TRAILING = ".,!?\"'" // keeps ';', which ends WIFI: payloads
    private val closingToOpening = mapOf(')' to '(', ']' to '[', '}' to '{', '>' to '<')

    /** Candidate links in order of appearance, at most [MAX_CANDIDATES], without wrapping punctuation. */
    fun extract(text: String): List<String> =
        text
            .take(MAX_INPUT_CHARS)
            .split(Regex("\\s+"))
            .asSequence()
            .mapNotNull(::candidate)
            .take(MAX_CANDIDATES)
            .toList()

    private fun candidate(token: String): String? {
        val core = token.trimStart { it in LEADING_WRAPPERS }
        if (core.isEmpty()) return null
        val scheme =
            schemePrefix
                .find(core)
                ?.groupValues
                ?.get(1)
                ?.lowercase()
        return when {
            scheme == "http" || scheme == "https" ->
                trimTrailing(core, TRAILING_PUNCTUATION)
                    .takeIf { it.length > scheme.length + "://".length }
            scheme != null && scheme in KNOWN_OTHER_SCHEMES ->
                trimTrailing(core, OTHER_SCHEME_TRAILING)
                    .takeIf { it.length > scheme.length + ":".length }
            else -> trimTrailing(core, TRAILING_PUNCTUATION).takeIf { schemeLessHttpUrl(it) != null }
        }
    }

    /** Drops trailing punctuation and closing brackets that have no opening partner in the link. */
    private fun trimTrailing(
        text: String,
        punctuation: String,
    ): String {
        var end = text.length
        while (end > 0) {
            val last = text[end - 1]
            val opening = closingToOpening[last]
            val drop =
                when {
                    last in punctuation -> true
                    opening != null -> {
                        val body = text.substring(0, end)
                        body.count { it == last } > body.count { it == opening }
                    }
                    else -> false
                }
            if (!drop) break
            end--
        }
        return text.substring(0, end)
    }
}
