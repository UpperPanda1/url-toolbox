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
            out.write(text[i].toString().toByteArray(Charsets.UTF_8))
            i++
        }
    }
    return out.toString(Charsets.UTF_8)
}

/** The byte a well-formed `%XX` at [index] stands for, or null. */
private fun escapedByteAt(
    text: String,
    index: Int,
): Int? {
    val digits = text.substring(index + 1, minOf(index + ESCAPE_LENGTH, text.length))
    return if (digits.length == 2 && digits.all(::isHex)) digits.toInt(HEX_RADIX) else null
}

private fun isHex(c: Char) = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
