package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class KeyedFieldsTest {
    @Test
    fun read_zxingWifiExample_givesEachField() {
        val fields = KeyedFields.read("T:WPA;S:mynetwork;P:mypass;;")
        fields.first("T") shouldBe "WPA"
        fields.first("S") shouldBe "mynetwork"
        fields.first("P") shouldBe "mypass"
    }

    @Test
    fun read_escapedSpecialCharacters_areUnescaped() {
        // ZXing wiki: SSID "foo;bar\baz" with the quotes is written \"foo\;bar\\baz\".
        KeyedFields.read("S:\\\"foo\\;bar\\\\baz\\\";;").first("S") shouldBe "\"foo;bar\\baz\""
    }

    @Test
    fun read_escapedColonAndComma_areUnescaped() {
        KeyedFields.read("P:a\\:b\\,c;;").first("P") shouldBe "a:b,c"
    }

    @Test
    fun read_unescapedQuotesAroundValue_areFlagged() {
        val field = KeyedFields.read("S:\"ABCD\";;").all("S").single()
        field.value shouldBe "\"ABCD\""
        field.quoted shouldBe true
        field.unquoted shouldBe "ABCD"
    }

    @Test
    fun read_escapedQuotesAroundValue_areNotAQuotedValue() {
        val field = KeyedFields.read("S:\\\"ABCD\\\";;").all("S").single()
        field.quoted shouldBe false
        field.unquoted shouldBe "\"ABCD\""
    }

    @Test
    fun read_escapedClosingQuote_isNotAQuotedValue() {
        val field = KeyedFields.read("S:\"abc\\\";;").all("S").single()
        field.quoted shouldBe false
        field.value shouldBe "\"abc\""
    }

    @Test
    fun read_keysAreCaseInsensitive_andKeptInOrder() {
        val fields = KeyedFields.read("tel:1;TEL:2;Tel:3;;")
        fields.all("TEL").map { it.value } shouldContainExactly listOf("1", "2", "3")
    }

    @Test
    fun read_missingTerminatorAndTrailingBackslash_doNotThrow() {
        KeyedFields.read("S:net\\").first("S") shouldBe "net\\"
        KeyedFields.read("S:net").first("S") shouldBe "net"
    }

    @Test
    fun read_fieldWithoutColon_isSkipped() {
        val fields = KeyedFields.read("junk;S:x;;")
        fields.first("S") shouldBe "x"
        fields.first("JUNK").shouldBeNull()
    }

    @Test
    fun read_emptyValue_isKeptAsEmpty() {
        KeyedFields.read("P:;S:x;;").first("P") shouldBe ""
    }

    @Test
    fun read_capsTheNumberOfFields() {
        val text = (1..500).joinToString("") { "TEL:$it;" }
        KeyedFields.read(text).all("TEL").size shouldBe KeyedFields.MAX_FIELDS
    }

    /** Written however a reader still takes it for the password: any capitals, spaces, a needless backslash, twice. */
    @Test
    fun aWifiCode_withoutItsPassword() {
        for (field in listOf(
            "P:lemon",
            "p:lemon",
            " P :lemon",
            "\\P:lemon",
            "P:\"lemon\"",
            "P:a\\;lemon",
            "P:x;P:lemon",
        )) {
            WifiParser.withoutPassword("WIFI:S:Cafe;$field;T:WPA;;") shouldBe "WIFI:S:Cafe;T:WPA"
        }
        WifiParser.withoutPassword("wifi:S:P\\:x;;") shouldBe "WIFI:S:P:x"
    }
}
