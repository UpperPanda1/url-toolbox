package io.github.upperpanda1.urltoolbox.core.url

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class OldCopiesTest {
    @Test
    fun oldCopiesOf_isTheListOfDaysOnWhichThePageWasKept() {
        mapOf(
            "https://www.example.org/lemon" to "https://web.archive.org/web/*/https://www.example.org/lemon",
            "http://example.org" to "https://web.archive.org/web/*/http://example.org/",
            "https://example.org/a?b=c&d=%20e" to "https://web.archive.org/web/*/https://example.org/a?b=c&d=%20e",
        ).forEach { (link, page) -> withClue(link) { oldCopiesOf(link) shouldBe page } }
    }

    @Test
    fun oldCopiesOf_leavesOutWhatIsPersonal() {
        oldCopiesOf("https://ada:secret@example.org/a?b=c#me") shouldBe
            "https://web.archive.org/web/*/https://example.org/a?b=c"
    }

    @Test
    fun oldCopiesOf_whatIsNoWebLink_hasNone() {
        for (link in listOf("mailto:ada@example.org", "javascript:alert(1)", "example", "")) {
            withClue(link) { oldCopiesOf(link).shouldBeNull() }
        }
    }
}
