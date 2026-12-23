package io.github.upperpanda1.urltoolbox.core.url.text

import io.kotest.matchers.shouldBe
import org.junit.Test

class HiddenCharactersTest {
    @Test
    fun isHidden_eachRangeEnd_isHidden() {
        listOf(
            0x00AD,
            0x034F,
            0x061C,
            0x115F,
            0x1160,
            0x17B4,
            0x17B5,
            0x180B,
            0x180F,
            0x200B,
            0x200F,
            0x2028,
            0x202E,
            0x2060,
            0x206F,
            0x2800,
            0x3164,
            0xFEFF,
            0xFFA0,
            0xFFF9,
            0xFFFB,
            0xE0000,
            0xE0FFF,
        ).filterNot(HiddenCharacters::isHidden) shouldBe emptyList()
    }

    @Test
    fun isHidden_neighboursOfEachRange_areVisible() {
        listOf(
            0x00AC,
            0x00AE,
            0x0350,
            0x061B,
            0x1161,
            0x17B6,
            0x1810,
            0x200A,
            0x2010,
            0x2027,
            0x202F,
            0x205F,
            0x2070,
            0x2801,
            0x3165,
            0xFEFE,
            0xFF9F,
            0xFFA1,
            0xFFFC,
            0xE1000,
            0xFE0F,
            'a'.code,
        ).filter(HiddenCharacters::isHidden) shouldBe emptyList()
    }

    @Test
    fun token_isTheCodePointInUPlusForm() {
        HiddenCharacters.token(0x200B) shouldBe "U+200B"
        HiddenCharacters.token(0xAD) shouldBe "U+00AD"
    }
}
