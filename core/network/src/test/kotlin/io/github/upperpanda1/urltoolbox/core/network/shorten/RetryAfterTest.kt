package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Instant

class RetryAfterTest {
    private val now = Instant.parse("2026-12-23T14:00:00Z")

    @Test
    fun retryAfterSeconds_secondsOrADate_elseNothing() {
        val cases =
            mapOf(
                "60" to 60L,
                " 5 " to 5L,
                "0" to 0L,
                "86400" to 86_400L,
                "86401" to 86_400L,
                "99999999999999999999" to null,
                "-1" to null,
                "soon" to null,
                "" to null,
                "Wed, 23 Dec 2026 14:02:00 GMT" to 120L,
                "Wed, 23 Dec 2026 13:00:00 GMT" to 0L,
                "Thu, 23 Dec 2027 14:00:00 GMT" to 86_400L,
                null to null,
            )
        for ((header, seconds) in cases) withClue(header) { retryAfterSeconds(header, now) shouldBe seconds }
    }
}
