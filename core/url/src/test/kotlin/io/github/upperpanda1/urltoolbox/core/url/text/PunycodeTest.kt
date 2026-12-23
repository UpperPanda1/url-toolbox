package io.github.upperpanda1.urltoolbox.core.url.text

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.net.IDN

class PunycodeTest {
    /** RFC 3492 section 7.1 samples (A, B, I and L), with an ASCII part, plus well-known hosts. */
    @Test
    fun decode_knownLabels() {
        listOf(
            "egbpdaj6bu4bxfgehfvwxn" to
                "\u0644\u064A\u0647\u0645\u0627\u0628\u062A\u0643\u0644\u0645\u0648\u0634\u0639\u0631\u0628\u064A\u061F",
            "ihqwcrb4cv8a8dqg056pqjye" to "\u4ED6\u4EEC\u4E3A\u4EC0\u4E48\u4E0D\u8BF4\u4E2D\u6587",
            "3B-ww4c5e180e575a65lsy2b" to "3\u5E74B\u7D44\u91D1\u516B\u5148\u751F",
            "bcher-kva" to "b\u00FCcher",
            "fa-hia" to "fa\u00DF",
        ).forEach { (code, text) -> withClue(code) { Punycode.decode(code) shouldBe text } }
    }

    @Test
    fun decode_brokenCodes_areNull() {
        listOf("", "\u00FC", "abc\u00FC-x", "99999999", "a-!", "zzzzzzzzzzzzzzzzzz").forEach {
            withClue(it) { Punycode.decode(it) shouldBe null }
        }
    }

    @Test
    fun toUnicodeHost_decodesEachLabelAndKeepsWhatItCannot() {
        toUnicodeHost("www.xn--bcher-kva.de") shouldBe "www.b\u00FCcher.de"
        toUnicodeHost("xn--faceook-3va.com") shouldBe "face\u00DFook.com"
        toUnicodeHost("xn--.com") shouldBe "xn--.com"
        // Plain ASCII dressed up as an international name, and a name with an invisible character.
        toUnicodeHost("xn--paypal-.com") shouldBe "xn--paypal-.com"
        toUnicodeHost("xn--ab-m1t.com") shouldBe "xn--ab-m1t.com"
    }

    @Test
    fun toUnicodeHost_agreesWithJavaForLettersBothAllow(): Unit =
        runBlocking {
            val letters = ('\u0430'..'\u044F') + ('\u4E00'..'\u4E40') + ('\u0985'..'\u098C') + ('a'..'z') + ('0'..'9')
            checkAll(300, Arb.list(Arb.element(letters), 1..12)) { chars ->
                val label = "\u0430" + chars.joinToString("")
                toUnicodeHost(IDN.toASCII(label, IDN.ALLOW_UNASSIGNED)) shouldBe label
            }
        }

    @Test
    fun toUnicodeHost_anyText_neverThrows(): Unit =
        runBlocking {
            checkAll(500, Arb.string(0..40)) { toUnicodeHost("xn--$it") }
        }
}
