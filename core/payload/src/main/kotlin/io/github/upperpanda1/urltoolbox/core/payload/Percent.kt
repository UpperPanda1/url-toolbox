package io.github.upperpanda1.urltoolbox.core.payload

import java.io.ByteArrayOutputStream

/** Percent-encoding as URIs use it (RFC 3986 §2.1), with UTF-8 bytes (RFC 6068 §2). */
internal object Percent {
    private const val UNRESERVED = "-._~"
    private const val HEX = "0123456789ABCDEF"
    private const val HEX_RADIX = 16
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_BITS = 4
    private const val NIBBLE_MASK = 0x0F
    private const val ASCII_END = 0x80

    private fun isKept(
        byte: Int,
        keep: String,
    ): Boolean {
        if (byte >= ASCII_END) return false
        val c = byte.toChar()
        return c.isLetterOrDigit() || c in UNRESERVED || c in keep
    }

    /** Decodes `%XX` escapes as UTF-8. A broken escape or invalid UTF-8 leaves the text as written. */
    fun decode(
        text: String,
        plusIsSpace: Boolean = false,
    ): String {
        if ('%' !in text && !(plusIsSpace && '+' in text)) return text
        val bytes = ByteArrayOutputStream(text.length)
        var i = 0
        while (i < text.length) {
            if (text[i] == '%') {
                bytes.write(hexByte(text, i + 1) ?: return text)
                i += ContentLines.ESCAPE_LENGTH
            } else {
                val asWritten = text.runUntil('%', from = i)
                val run = if (plusIsSpace) asWritten.replace('+', ' ') else asWritten
                bytes.write(run.toByteArray(Charsets.UTF_8))
                i += run.length
            }
        }
        return Utf8.decodeStrict(bytes.toByteArray()) ?: text
    }

    /** Everything before the next [stop]. Encoded in one piece, so the two halves of an emoji stay together. */
    fun String.runUntil(
        stop: Char,
        from: Int,
    ): String = substring(from, indexOf(stop, from).takeIf { it >= 0 } ?: length)

    /** The byte written as two hex digits at [at], or null when there aren't two hex digits there. */
    fun hexByte(
        text: String,
        at: Int,
    ): Int? {
        if (at + 1 >= text.length) return null
        val high = Character.digit(text[at], HEX_RADIX)
        val low = Character.digit(text[at + 1], HEX_RADIX)
        return if (high < 0 || low < 0) null else high * HEX_RADIX + low
    }

    /** Encodes everything except ASCII letters, digits, `-._~` and the characters in [keep]. */
    fun encode(
        text: String,
        keep: String = "",
    ): String {
        val out = StringBuilder(text.length)
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            val b = byte.toInt() and BYTE_MASK
            if (isKept(b, keep)) {
                out.append(b.toChar())
            } else {
                out.append('%').append(HEX[b shr NIBBLE_BITS]).append(HEX[b and NIBBLE_MASK])
            }
        }
        return out.toString()
    }
}

/** Strict UTF-8 decoding: null instead of replacement characters when the bytes aren't valid. */
internal object Utf8 {
    fun decodeStrict(bytes: ByteArray): String? =
        try {
            Charsets.UTF_8
                .newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: java.nio.charset.CharacterCodingException) {
            null
        }
}
