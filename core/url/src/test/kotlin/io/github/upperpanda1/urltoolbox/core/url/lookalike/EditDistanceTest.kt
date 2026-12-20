package io.github.upperpanda1.urltoolbox.core.url.lookalike

import io.kotest.matchers.shouldBe
import org.junit.Test

class EditDistanceTest {
    @Test
    fun damerauLevenshtein_basicEdits() {
        damerauLevenshtein("paypal", "paypal", max = 2) shouldBe 0
        damerauLevenshtein("paypal", "paypall", max = 2) shouldBe 1 // insertion
        damerauLevenshtein("paypal", "paypl", max = 2) shouldBe 1 // deletion
        damerauLevenshtein("paypal", "paypel", max = 2) shouldBe 1 // substitution
        damerauLevenshtein("paypal", "papyal", max = 2) shouldBe 1 // transposition
        damerauLevenshtein("netflix", "netlfix", max = 2) shouldBe 1
    }

    @Test
    fun damerauLevenshtein_overMax_returnsMaxPlusOne() {
        damerauLevenshtein("paypal", "example", max = 2) shouldBe 3
        damerauLevenshtein("a", "abcdef", max = 1) shouldBe 2
    }

    @Test
    fun damerauLevenshtein_emptyStrings() {
        damerauLevenshtein("", "", max = 2) shouldBe 0
        damerauLevenshtein("", "ab", max = 2) shouldBe 2
        damerauLevenshtein("abc", "", max = 2) shouldBe 3
    }

    @Test
    fun damerauLevenshtein_isSymmetric() {
        for ((a, b) in listOf("amazon" to "amazom", "google" to "gogle", "bankofamerica" to "bankofamerca")) {
            damerauLevenshtein(a, b, max = 3) shouldBe damerauLevenshtein(b, a, max = 3)
        }
    }
}
