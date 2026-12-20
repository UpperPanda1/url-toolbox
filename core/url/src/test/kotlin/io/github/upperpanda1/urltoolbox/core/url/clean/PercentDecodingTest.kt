package io.github.upperpanda1.urltoolbox.core.url.clean

import io.kotest.matchers.shouldBe
import org.junit.Test

class PercentDecodingTest {
    @Test
    fun percentDecode_utf8Escapes_decoded() {
        percentDecode("a%20b%E2%9C%93") shouldBe "a b✓"
    }

    @Test
    fun percentDecode_malformedEscapes_keptAsWritten() {
        percentDecode("100%") shouldBe "100%"
        percentDecode("%G1x") shouldBe "%G1x"
        percentDecode("%+1") shouldBe "%+1"
        percentDecode("%4") shouldBe "%4"
    }

    @Test
    fun percentDecode_plusSign_isNotASpace() {
        percentDecode("a+b") shouldBe "a+b"
    }

    @Test
    fun percentDecode_noEscapes_returnsInput() {
        percentDecode("plain") shouldBe "plain"
    }

    @Test
    fun percentDecode_supplementaryCharacterBesideEscape_keptIntact() {
        // A surrogate pair must be encoded as one character, not as two broken halves.
        percentDecode("\uD835\uDC29%41") shouldBe "\uD835\uDC29A"
        percentDecode("a\uD83D\uDE00%20b") shouldBe "a\uD83D\uDE00 b"
    }
}
