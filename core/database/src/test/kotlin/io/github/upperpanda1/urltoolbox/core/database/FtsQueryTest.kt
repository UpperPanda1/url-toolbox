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
        FtsQuery.of("example.com/path?x=1") shouldBe "\"example com path x 1*\""
    }

    @Test
    fun lettersBeyondAscii_stayInWords() {
        FtsQuery.of("Grüße 漢字") shouldBe "\"Grüße*\" \"漢字*\""
    }

    /** Loose pieces find too much: 192.168 would find 10.1.192.5 168. */
    @Test
    fun thePiecesOfOneWord_belongTogether() {
        FtsQuery.of("192.168 .org") shouldBe "\"192 168*\" \"org*\""
        // FTS splits at Bengali vowel signs.
        FtsQuery.of("\u09AC\u09BE\u0982\u09B2\u09BE") shouldBe "\"\u09AC \u09B2*\""
        FtsQuery.of((1..40).joinToString(".")) shouldBe "\"${(1..16).joinToString(" ")}*\""
    }

    /** The index folds a letter with its accent; a typed letter with a loose accent would be split at it. */
    @Test
    fun aLooseAccent_joinsItsLetter() {
        FtsQuery.of("re\u0301sume\u0301") shouldBe "\"r\u00E9sum\u00E9*\""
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
