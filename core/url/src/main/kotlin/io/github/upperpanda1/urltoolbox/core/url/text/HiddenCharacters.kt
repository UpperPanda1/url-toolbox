package io.github.upperpanda1.urltoolbox.core.url.text

/**
 * Characters that show nothing or change the reading direction: Unicode's default-ignorable code points and
 * the blanks used as fake spaces (Hangul fillers, the empty Braille pattern). One list, so the engine's
 * warning and the link as displayed always agree (SE-5). Emoji variation selectors (U+FE0E, U+FE0F) are left
 * out: they only choose how the character before them is drawn, and honest emoji links have them.
 */
object HiddenCharacters {
    private val ranges =
        listOf(
            0x00AD..0x00AD,
            0x034F..0x034F,
            0x061C..0x061C,
            0x115F..0x1160,
            0x17B4..0x17B5,
            0x180B..0x180F,
            0x200B..0x200F,
            0x2028..0x202E,
            0x2060..0x206F,
            0x2800..0x2800,
            0x3164..0x3164,
            0xFEFF..0xFEFF,
            0xFFA0..0xFFA0,
            0xFFF9..0xFFFB,
            0xE0000..0xE0FFF,
        )

    fun isHidden(codePoint: Int): Boolean = ranges.any { codePoint in it }

    /** How a hidden character is shown so it can be seen: `U+200B`. */
    fun token(codePoint: Int): String = "U+%04X".format(codePoint)
}
