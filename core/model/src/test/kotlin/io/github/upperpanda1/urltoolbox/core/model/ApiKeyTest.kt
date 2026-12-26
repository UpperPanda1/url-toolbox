package io.github.upperpanda1.urltoolbox.core.model

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class ApiKeyTest {
    @Test
    fun of_takesOffWhatIsNotPartOfTheKey() {
        for (typed in listOf("spoo_made-up", "  spoo_made-up\n", "Bearer spoo_made-up", "bearer \tspoo_made-up ")) {
            ApiKey.of(typed)?.secret shouldBe "spoo_made-up"
        }
    }

    @Test
    fun of_whatCannotBeAKey_isNull() {
        val wrong =
            listOf(
                "",
                " ",
                "short12",
                "Bearer ",
                "made up key",
                "made\nup-key",
                "made-\u00FCp-key",
                "made\u200Bup-key",
                "k".repeat(513),
            )
        for (typed in wrong) ApiKey.of(typed).shouldBeNull()
        ApiKey.of("k".repeat(8))?.secret shouldBe "k".repeat(8)
        ApiKey.of("k".repeat(512))?.secret shouldBe "k".repeat(512)
    }

    @Test
    fun toString_doesNotTellTheKey() {
        ApiKey.of("spoo_made-up").toString() shouldBe "ApiKey"
    }
}
