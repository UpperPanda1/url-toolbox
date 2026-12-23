package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import org.junit.Test

class ShortenerAnalyzerTest {
    private val analyzer = ShortenerAnalyzer.bundled()

    @Test
    fun knownShortener_isInfo() =
        analyzer.check(
            FindingKind.KNOWN_SHORTENER,
            Severity.INFO,
            positives =
                listOf(
                    "https://bit.ly/x",
                    "https://t.co/abc",
                    "https://tinyurl.com/y",
                    "https://is.gd/z",
                    "https://v.gd/q",
                    "https://spoo.me/a",
                    "https://t.ly/b",
                    "https://www.bit.ly/c",
                ),
            negatives =
                listOf(
                    "https://ex.com/",
                    "https://bitly.example.com/",
                    "https://notbit.ly.example/",
                    "https://t.com/",
                    // Always one known service, or a page of its own: nothing is hidden.
                    "https://youtu.be/dQw4w9WgXcQ",
                    "https://t.me/channel",
                    "https://linktr.ee/someone",
                    "https://flic.kr/p/abc",
                    // The service's own front page.
                    "https://bit.ly/",
                    "https://tinyurl.com",
                ),
        )

    @Test
    fun bundledList_hasAtLeast100Hosts() {
        ShortenerAnalyzer.bundledHosts().size shouldBeGreaterThanOrEqual 100
    }

    /** Or a link we made ourselves would be offered for shortening again, which is.gd's terms forbid. */
    @Test
    fun bundledHosts_everyServiceWeShortenWith_isKnown() {
        ShortenerAnalyzer.bundledHosts() shouldContainAll ShortenerId.entries.map { it.host }
    }
}
