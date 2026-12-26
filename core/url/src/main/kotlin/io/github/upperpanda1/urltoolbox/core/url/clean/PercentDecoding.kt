package io.github.upperpanda1.urltoolbox.core.url.clean

import java.io.ByteArrayOutputStream

private const val HEX_RADIX = 16
private const val ESCAPE_LENGTH = 3

/**
 * Decodes `%XX` escapes as UTF-8. Lenient: a malformed escape is kept as written instead of throwing,
 * because links come from untrusted text. `+` is left alone (it only means space in form bodies).
 */
internal fun percentDecode(text: String): String {
    if ('%' !in text) return text
    val out = ByteArrayOutputStream(text.length)
    var i = 0
    while (i < text.length) {
        val byte = if (text[i] == '%') escapedByteAt(text, i) else null
        if (byte != null) {
            out.write(byte)
            i += ESCAPE_LENGTH
        } else {
            // Copy the whole run up to the next '%' at once, so surrogate pairs are encoded together.
            val next = nextPercentOrEnd(text, i + 1)
            out.write(text.substring(i, next).toByteArray(Charsets.UTF_8))
            i = next
        }
    }
    // Not out.toString(charset): Android has that only since 13 (scripts/check_min_api.py).
    return String(out.toByteArray(), Charsets.UTF_8)
}

private fun nextPercentOrEnd(
    text: String,
    from: Int,
): Int = text.indexOf('%', from).takeIf { it >= 0 } ?: text.length

/** The byte a well-formed `%XX` at [index] stands for, or null. */
private fun escapedByteAt(
    text: String,
    index: Int,
): Int? {
    val digits = text.substring(index + 1, minOf(index + ESCAPE_LENGTH, text.length))
    return if (digits.length == 2 && digits.all(::isHex)) digits.toInt(HEX_RADIX) else null
}

private fun isHex(c: Char) = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
