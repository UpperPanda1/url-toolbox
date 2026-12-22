package io.github.upperpanda1.urltoolbox.core.database

/**
 * Turns what a person types into a safe FTS4 query: every word becomes a quoted prefix term, so
 * operators (`OR`, `NEAR`, `-`, `*`, quotes) in the input are plain text and can't make the query
 * malformed. Words are split as the `unicode61` tokenizer splits them, at anything not a letter or digit.
 */
object FtsQuery {
    const val MAX_TERMS = 8

    /** Null when the input has no letters or digits, so there is nothing to search for. */
    fun of(input: String): String? =
        input
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }
            .take(MAX_TERMS)
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" ") { "\"$it*\"" }
}
