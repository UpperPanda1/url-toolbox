package io.github.upperpanda1.urltoolbox.core.url.text

/**
 * Invisible and direction-changing characters (url-safety-engine.md §3, plus soft hyphen and
 * U+2060–2064). One list, so the engine's warning and the link as displayed always agree (SE-5).
 */
object HiddenCharacters {
    private val ranges =
        listOf(
            0x200B..0x200F,
            0x202A..0x202E,
            0x2060..0x2064,
            0x2066..0x2069,
            0xFEFF..0xFEFF,
            0x00AD..0x00AD,
        )

    fun isHidden(codePoint: Int): Boolean = ranges.any { codePoint in it }

    /** How a hidden character is shown so it can be seen: `U+200B`. */
    fun token(codePoint: Int): String = "U+%04X".format(codePoint)
}
