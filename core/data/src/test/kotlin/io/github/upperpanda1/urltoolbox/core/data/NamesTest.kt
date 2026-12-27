package io.github.upperpanda1.urltoolbox.core.data

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test

class NamesTest {
    @Test
    fun cleanName_isOneLineWithoutSpaceAround() {
        cleanName("  Office\n  Wi-Fi\t ") shouldBe "Office Wi-Fi"
        cleanName("\u00A0Work\u00A0\u00A0trip\u3000") shouldBe "Work trip"
    }

    @Test
    fun cleanName_ofNothingToSee_isEmpty() {
        listOf("", "  \n", "\u200B\u200E", "\u200D \u200C", "\u0000\u0007").forEach { cleanName(it) shouldBe "" }
    }

    @Test
    fun cleanName_dropsMarksThatHideOrTurnText_andKeepsThoseLettersNeed() {
        cleanName("a\u202Eb\u200Bc") shouldBe "abc"
        cleanName("র\u200D্যাব") shouldBe "র\u200D্যাব"
        cleanName("👩\u200D🍳") shouldBe "👩\u200D🍳"
    }

    @Test
    fun cleanName_twoWaysOfWritingALetter_areStoredAsOne() {
        cleanName("Cafe\u0301") shouldBe "Caf\u00E9"
    }

    @Test
    fun cleanName_endsAfter40Letters_neverInTheMiddleOfOne() {
        cleanName("a".repeat(41)) shouldBe "a".repeat(40)
        cleanName("a".repeat(39) + "👍👍") shouldBe "a".repeat(39) + "👍"
        cleanName("a".repeat(39) + "👩\u200D🍳") shouldBe "a".repeat(39)
        cleanName("a".repeat(39) + " b") shouldBe "a".repeat(39)
        cleanName("e" + "\u0323\u0301".repeat(60)).codePointCount(0, 40) shouldBe 40
    }

    @Test
    fun cleanName_neverFails_isNeverTooLong_andHasNothingLeftToClean() =
        runBlocking<Unit> {
            checkAll(2_000, Arb.string(0..90)) { typed ->
                val name = cleanName(typed)
                (name.codePointCount(0, name.length) <= MAX_NAME) shouldBe true
                cleanName(name) shouldBe name
            }
        }

    @Test
    fun tagNames_partedByCommas_withoutHashOrDoubles() {
        tagNames("wifi, #guests ,, WiFi,# to check") shouldContainExactly listOf("wifi", "guests", "to check")
        tagNames("ওয়াইফাই、宿، سفر") shouldContainExactly listOf("ওয়াইফাই", "宿", "سفر")
        tagNames(" , #") shouldContainExactly emptyList()
        tagNames("c#") shouldContainExactly listOf("c#")
    }

    @Test
    fun sameName_ignoresCapitals_inEveryAlphabet() {
        sameName("Über", "über") shouldBe true
        sameName("ΑΘΗΝΑ", "αθηνα") shouldBe true
        // The last letter has a small form of its own.
        sameName("ΝΊΚΟΣ", "νίκος") shouldBe true
        sameName("Work", "Works") shouldBe false
    }
}
