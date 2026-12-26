package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.matchers.shouldBe
import org.junit.Test

class PercentTest {
    @Test
    fun decode_utf8Sequences() {
        // RFC 6068 §2: caf%C3%A9 is "café".
        Percent.decode("caf%C3%A9") shouldBe "café"
    }

    @Test
    fun decode_plusStaysAPlusUnlessAsked() {
        Percent.decode("bill+ietf") shouldBe "bill+ietf"
        Percent.decode("a+b", plusIsSpace = true) shouldBe "a b"
    }

    @Test
    fun decode_brokenEscapes_areKeptAsWritten() {
        Percent.decode("100%") shouldBe "100%"
        Percent.decode("%ZZ%4") shouldBe "%ZZ%4"
    }

    @Test
    fun decode_invalidUtf8_isKeptAsWritten() {
        Percent.decode("%C3%28") shouldBe "%C3%28"
    }

    @Test
    fun decode_emojiWrittenAsItIsBesideAnEscape_staysWhole() {
        // Two UTF-16 characters, one letter: encoded one by one they become question marks.
        Percent.decode("See you \uD83D\uDE00%20there") shouldBe "See you \uD83D\uDE00 there"
        Percent.decode("\uD83D\uDE00+%41", plusIsSpace = true) shouldBe "\uD83D\uDE00 A"
    }

    @Test
    fun encode_keepsUnreservedAndEncodesTheRest() {
        Percent.encode("a b&c=d?e#f%g+h,é") shouldBe "a%20b%26c%3Dd%3Fe%23f%25g%2Bh%2C%C3%A9"
        Percent.encode("Az09-._~") shouldBe "Az09-._~"
    }

    @Test
    fun encode_canKeepAtSign() {
        Percent.encode("a@b.c", keep = "@") shouldBe "a@b.c"
    }
}
