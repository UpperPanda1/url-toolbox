package io.github.upperpanda1.urltoolbox.core.model

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class ShorteningTest {
    private val spoo = ShortenerId.SPOO_ME.ending.shouldNotBeNull()
    private val isGd = ShortenerId.IS_GD.ending.shouldNotBeNull()

    @Test
    fun accepts_lengthAtBothEnds() {
        for ((rule, shortest, longest) in listOf(Triple(spoo, 3, 16), Triple(isGd, 5, 30))) {
            withClue("$shortest to $longest") {
                rule.accepts("a".repeat(shortest - 1)) shouldBe false
                rule.accepts("a".repeat(shortest)) shouldBe true
                rule.accepts("a".repeat(longest)) shouldBe true
                rule.accepts("a".repeat(longest + 1)) shouldBe false
            }
        }
        spoo.accepts("") shouldBe false
    }

    @Test
    fun accepts_hyphenOnlyWhereTheServiceTakesIt() {
        spoo.accepts("lemon-tart") shouldBe true
        isGd.accepts("lemon-tart") shouldBe false
        isGd.accepts("Lemon_tart9") shouldBe true
        spoo.accepts("Lemon_tart9") shouldBe true
    }

    /** `é`, an Arabic digit, a full-width letter, a space, a slash and an emoji. */
    @Test
    fun accepts_anythingButPlainLettersAndDigits_isRefused() {
        for (odd in listOf(
            "caf\u00E9s",
            "abcd\u0663",
            "\uFF41bcde",
            "lemon tart",
            "lemon/tart",
            "abcde\uD83C\uDF4B",
            "a.b.c",
        )) {
            withClue(odd) { spoo.accepts(odd) shouldBe false }
        }
    }

    @Test
    fun services_offerOnlyWhatTheirDocumentationDoes() {
        ShortenerId.V_GD.ending shouldBe ShortenerId.IS_GD.ending
        ShortenerId.TINYURL.ending.shouldBeNull()
        ShortenerId.entries.associate { it.host to it.maxLink } shouldBe
            mapOf(
                "spoo.me" to null,
                "is.gd" to 5_000,
                "v.gd" to 5_000,
                "tinyurl.com" to null,
                "t.ly" to null,
                "smartlnks.com" to null,
            )
    }

    @Test
    fun services_withAKey() {
        ShortenerId.entries.filter { it.needsKey } shouldBe listOf(ShortenerId.T_LY)
        ShortenerId.entries.mapNotNull { it.keyOwner } shouldBe
            listOf(KeyOwner.SPOO_ME, KeyOwner.TINYURL, KeyOwner.T_LY)
        ShortenerId.TINYURL.ending(withKey = false).shouldBeNull()
        ShortenerId.TINYURL.ending(withKey = true) shouldBe EndingRule(5..30, hyphen = false)
        for (service in ShortenerId.entries - ShortenerId.TINYURL) service.ending(true) shouldBe service.ending
    }
}
