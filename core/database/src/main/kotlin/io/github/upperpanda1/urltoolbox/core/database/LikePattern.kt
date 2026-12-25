package io.github.upperpanda1.urltoolbox.core.database

import java.text.Normalizer

/** What a person types as a pattern for `LIKE … ESCAPE '\'`. */
object LikePattern {
    fun prefixOf(input: String): String =
        Normalizer
            .normalize(input.trim(), Normalizer.Form.NFC)
            .replace(Regex("[\\\\%_]")) { "\\" + it.value } + "%"
}
