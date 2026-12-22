package io.github.upperpanda1.urltoolbox.core.database

import io.kotest.matchers.shouldBe
import org.junit.Test

class FtsQueryTest {
    @Test
    fun words_becomeQuotedPrefixTerms() {
        FtsQuery.of("bit ly") shouldBe "\"bit*\" \"ly*\""
    }

    @Test
    fun punctuationAndQuerySyntax_onlySeparateWords() {
        FtsQuery.of("\"a\" OR -b* (c)") shouldBe "\"a*\" \"OR*\" \"b*\" \"c*\""
        FtsQuery.of("example.com/path?x=1") shouldBe "\"example*\" \"com*\" \"path*\" \"x*\" \"1*\""
    }

    @Test
    fun lettersBeyondAscii_stayInWords() {
        FtsQuery.of("Grüße 漢字") shouldBe "\"Grüße*\" \"漢字*\""
    }

    @Test
    fun nothingToSearch_isNull() {
        FtsQuery.of("") shouldBe null
        FtsQuery.of("  -- ** \"\" ") shouldBe null
    }

    @Test
    fun longInput_keepsTheFirstWordsOnly() {
        FtsQuery.of((1..20).joinToString(" ") { "w$it" }) shouldBe
            (1..FtsQuery.MAX_TERMS).joinToString(" ") { "\"w$it*\"" }
    }
}
