package io.github.upperpanda1.urltoolbox.core.url.lookalike

import java.text.Normalizer

/**
 * UTS #39 skeletons, restricted to characters that look like ASCII letters and digits: two strings
 * with the same skeleton look alike (`раураl` and `paypal`). The table is generated from Unicode's
 * confusables.txt by scripts/gen_confusables.py.
 */
object Confusables {
    private val table: Map<Int, String> by lazy {
        val stream =
            checkNotNull(Confusables::class.java.getResourceAsStream("/unicode/confusables-ascii.txt")) {
                "confusables-ascii.txt missing"
            }
        stream.bufferedReader().useLines { lines ->
            lines
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .associate { line ->
                    val (source, target) = line.split('\t', limit = 2)
                    source.toInt(HEX_RADIX) to target
                }
        }
    }

    /** NFD, map each code point through the table, NFD again, then lower case. */
    fun skeleton(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        val mapped =
            buildString {
                decomposed.codePoints().forEach { cp -> table[cp]?.let(::append) ?: appendCodePoint(cp) }
            }
        return Normalizer.normalize(mapped, Normalizer.Form.NFD).lowercase()
    }

    private const val HEX_RADIX = 16
}
