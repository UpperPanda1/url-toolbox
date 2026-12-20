package io.github.upperpanda1.urltoolbox.core.url.lookalike

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Test

class ConfusablesTest {
    @Test
    fun skeleton_cyrillicPaypal_equalsLatin() {
        Confusables.skeleton("раураl") shouldBe Confusables.skeleton("paypal")
    }

    @Test
    fun skeleton_cyrillicCapitals_equalLatinLowercase() {
        Confusables.skeleton("РАУРАL") shouldBe Confusables.skeleton("paypal")
    }

    @Test
    fun skeleton_greekOmicron_mapsToO() {
        Confusables.skeleton("gοοgle") shouldBe "google"
    }

    @Test
    fun skeleton_digitsLookingLikeLetters_mapToThem() {
        // Unicode 17.0.0 maps 1 -> l and 0 -> O, so paypa1 and g00gle share a skeleton with the real names.
        Confusables.skeleton("paypa1") shouldBe Confusables.skeleton("paypal")
        Confusables.skeleton("g00gle") shouldBe "google"
    }

    @Test
    fun skeleton_mAndRn_shareASkeleton() {
        Confusables.skeleton("rnicrosoft") shouldBe Confusables.skeleton("microsoft")
    }

    @Test
    fun skeleton_plainAsciiWithoutLookalikePairs_unchanged() {
        Confusables.skeleton("ebay") shouldBe "ebay"
    }

    @Test
    fun skeleton_isAComparisonKeyNotReadableText() {
        // m maps to its prototype "rn", so a skeleton is only for comparing, never for showing.
        Confusables.skeleton("example") shouldBe "exarnple"
    }

    @Test
    fun skeleton_differentWords_differ() {
        Confusables.skeleton("paypal") shouldNotBe Confusables.skeleton("payment")
    }

    @Test
    fun skeleton_accentedLetter_keepsTheMark() {
        // NFD splits é into e + combining acute; the mark has no ASCII prototype and stays, so
        // accented names don't collide with plain ones (the mixed-script check covers the rest).
        Confusables.skeleton("café") shouldNotBe Confusables.skeleton("cafe")
    }

    @Test
    fun skeleton_charactersOutsideTheTable_kept() {
        Confusables.skeleton("日本") shouldBe "日本"
    }
}
