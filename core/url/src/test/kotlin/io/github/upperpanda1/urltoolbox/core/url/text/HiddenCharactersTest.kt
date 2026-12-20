package io.github.upperpanda1.urltoolbox.core.url.text

import io.kotest.matchers.shouldBe
import org.junit.Test

class HiddenCharactersTest {
    @Test
    fun isHidden_eachRangeEnd_isHidden() {
        listOf(0x200B, 0x200F, 0x202A, 0x202E, 0x2060, 0x2064, 0x2066, 0x2069, 0xFEFF, 0x00AD)
            .filterNot(HiddenCharacters::isHidden) shouldBe emptyList()
    }

    @Test
    fun isHidden_neighboursOfEachRange_areVisible() {
        listOf(0x200A, 0x2010, 0x2029, 0x202F, 0x205F, 0x2065, 0x206A, 0xFEFE, 0xFF00, 0x00AC, 0x00AE, 'a'.code)
            .filter(HiddenCharacters::isHidden) shouldBe emptyList()
    }

    @Test
    fun token_isTheCodePointInUPlusForm() {
        HiddenCharacters.token(0x200B) shouldBe "U+200B"
        HiddenCharacters.token(0xAD) shouldBe "U+00AD"
    }
}
