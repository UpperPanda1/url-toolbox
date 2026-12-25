package io.github.upperpanda1.urltoolbox.core.payload

/**
 * Reads `KEY:value;KEY:value;;` text, the shape shared by Wi-Fi, MECARD, BIZCARD, MATMSG and MEBKM
 * codes (ZXing wiki *Barcode Contents*). A backslash makes the next character literal (`\;`, `\:`,
 * `\,`, `\"`, `\\`); keys are case-insensitive. One pass over the text, no regular expressions.
 */
internal class KeyedFields private constructor(
    private val fields: List<Pair<String, Field>>,
) {
    /**
     * One value. [value] is unescaped; [quoted] says the written value was wrapped in double quotes
     * that were not escaped, which Wi-Fi codes use for names that could be read as hex.
     */
    data class Field(
        val value: String,
        val quoted: Boolean,
    ) {
        val unquoted: String get() = if (quoted) value.substring(1, value.length - 1) else value
    }

    fun all(key: String): List<Field> = fields.filter { it.first == key.uppercase() }.map { it.second }

    /** Everything but the fields called [key], as text again. */
    fun textWithout(key: String): String =
        fields.filter { it.first != key.uppercase() }.joinToString(";") { "${it.first}:${it.second.value}" }

    fun first(key: String): String? = all(key).firstOrNull()?.value

    /** The value with unescaped surrounding quotes removed. */
    fun firstUnquoted(key: String): String? = all(key).firstOrNull()?.unquoted

    companion object {
        /** More fields than this are ignored, so a hostile code can't make a list grow without end. */
        const val MAX_FIELDS = 64

        fun read(text: String): KeyedFields {
            val fields = mutableListOf<Pair<String, Field>>()
            var i = 0
            while (i < text.length && fields.size < MAX_FIELDS) {
                val parsed = readField(text, i)
                i = parsed.next
                val raw = parsed.field ?: continue
                fields += raw
            }
            return KeyedFields(fields)
        }

        private class Parsed(
            val field: Pair<String, Field>?,
            val next: Int,
        )

        /** Reads from [start] to the next unescaped `;`; the key ends at the first unescaped `:`. */
        private fun readField(
            text: String,
            start: Int,
        ): Parsed {
            val end = indexOfUnescaped(text, ';', start).let { if (it < 0) text.length else it }
            val colon = indexOfUnescaped(text, ':', start, until = end).takeIf { it >= 0 }
            val key = colon?.let { unescape(text.substring(start, it)).trim().uppercase() }
            val field =
                if (colon == null || key.isNullOrEmpty()) {
                    null
                } else {
                    val raw = text.substring(colon + 1, end)
                    key to Field(unescape(raw), isQuoted(raw))
                }
            return Parsed(field, end + 1)
        }

        /**
         * The index of [char] in [from] until [until] that isn't escaped with a backslash, or -1. The
         * bound keeps a code made of thousands of empty fields linear rather than quadratic.
         */
        private fun indexOfUnescaped(
            text: String,
            char: Char,
            from: Int,
            until: Int = text.length,
        ): Int {
            var i = from
            while (i < until) {
                when (text[i]) {
                    '\\' -> i++
                    char -> return i
                }
                i++
            }
            return -1
        }

        private fun unescape(raw: String): String {
            val out = StringBuilder(raw.length)
            var i = 0
            while (i < raw.length) {
                if (raw[i] == '\\' && i + 1 < raw.length) i++
                out.append(raw[i])
                i++
            }
            return out.toString()
        }

        /** Wrapped in double quotes, the closing one not escaped (an even run of backslashes before it). */
        private fun isQuoted(raw: String): Boolean {
            if (raw.length < 2 || raw.first() != '"' || raw.last() != '"') return false
            val backslashes = raw.dropLast(1).takeLastWhile { it == '\\' }.length
            return backslashes % 2 == 0
        }
    }
}
