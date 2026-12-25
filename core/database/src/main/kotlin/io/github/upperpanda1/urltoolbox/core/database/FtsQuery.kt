package io.github.upperpanda1.urltoolbox.core.database

import java.text.Normalizer

/**
 * Turns what a person types into a safe FTS4 query: every word becomes a quoted phrase, so operators (`OR`, `NEAR`,
 * `-`, `*`, quotes) in the input are plain text and can't make the query malformed. Words are split as the
 * `unicode61` tokenizer splits them, at anything not a letter or digit. Those pieces must stand next to each other,
 * as they did when typed: `192.168`, and every Bengali word with a vowel sign in it. The last one may go on.
 */
object FtsQuery {
    const val MAX_TERMS = 8

    /** Matches nothing, where a query is needed all the same. */
    const val NOTHING = "\"\""
    private const val MAX_PIECES = 16

    /** Null when the input has no letters or digits, so there is nothing to search for. */
    fun of(input: String): String? =
        Normalizer
            .normalize(input, Normalizer.Form.NFC)
            .split(Regex("\\s+"))
            .map { word -> word.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.take(MAX_PIECES) }
            .filter { it.isNotEmpty() }
            .take(MAX_TERMS)
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" ") { pieces -> "\"${pieces.joinToString(" ")}*\"" }
}
