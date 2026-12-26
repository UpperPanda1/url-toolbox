package io.github.upperpanda1.urltoolbox.core.url.trace

/** Character references as far as an address needs them; any other stays as written. */
internal object HtmlEntities {
    private val reference = Regex("&(?:#[xX]([0-9a-fA-F]+);?|#([0-9]+);?|([a-zA-Z]+);)")
    private const val HEX_RADIX = 16

    fun decode(text: String): String =
        if ('&' !in text) {
            text
        } else {
            reference.replace(text) { match ->
                val (hex, decimal, name) = match.destructured
                when {
                    hex.isNotEmpty() -> character(hex.toIntOrNull(HEX_RADIX))
                    decimal.isNotEmpty() -> character(decimal.toIntOrNull())
                    else -> NAMED[name]
                } ?: match.value
            }
        }

    private fun character(codePoint: Int?): String? =
        codePoint?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) }

    private val NAMED =
        mapOf(
            "amp" to "&",
            "quot" to "\"",
            "apos" to "'",
            "lt" to "<",
            "gt" to ">",
            "Tab" to "\t",
            "NewLine" to "\n",
            "colon" to ":",
            "sol" to "/",
            "bsol" to "\\",
            "period" to ".",
            "quest" to "?",
            "num" to "#",
            "equals" to "=",
            "commat" to "@",
            "percnt" to "%",
            "semi" to ";",
            "comma" to ",",
            "lowbar" to "_",
        )
}
