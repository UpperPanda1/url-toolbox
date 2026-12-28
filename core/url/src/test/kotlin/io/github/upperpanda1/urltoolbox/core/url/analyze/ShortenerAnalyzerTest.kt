package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.kotest.matchers.collections.shouldBeEmpty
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

    /** A printed code nearly always holds one of these, and says nothing about where it goes. */
    @Test
    fun qrCodeService_isInfo() =
        analyzer.check(
            FindingKind.KNOWN_SHORTENER,
            Severity.INFO,
            positives =
                listOf(
                    "https://qrco.de/bgP6vx",
                    "https://me-qr.com/AbC123",
                    "https://qrs.ly/xyz",
                    "https://qr.io/r/abc",
                    "https://qrfy.io/p/abc",
                    "https://q-r.to/abc",
                    "https://opn.to/a/abc",
                    "https://share.google/AbCdEf",
                ),
            negatives =
                listOf(
                    "https://me-qr.com/",
                    // Always one known service, as t.me is.
                    "https://maps.app.goo.gl/AbCdEf",
                    "https://vm.tiktok.com/AbCdEf/",
                    "https://a.co/d/abc",
                ),
        )

    @Test
    fun bundledList_isWrittenAsItIsLookedUp() {
        val hosts = ShortenerAnalyzer.bundledHosts()

        hosts.size shouldBeGreaterThanOrEqual 300
        hosts.filter { it.startsWith("www.") || ' ' in it || '/' in it || '.' !in it }.shouldBeEmpty()
    }

    /** One of these reads its links as "Can't tell yet", so an ordinary site must never be on the list. */
    @Test
    fun bundledList_holdsNoOrdinarySite() {
        val ordinary = listOf("youtu.be", "db.tt", "song.link", "rebrandly.com", "dub.co", "wa.me", "forms.gle")

        ShortenerAnalyzer.bundledHosts().intersect(ordinary.toSet()).shouldBeEmpty()
    }

    /** Or a link we made ourselves would be offered for shortening again, which is.gd's terms forbid. */
    @Test
    fun bundledHosts_everyServiceWeShortenWith_isKnown() {
        ShortenerAnalyzer.bundledHosts() shouldContainAll ShortenerId.entries.map { it.host }
    }
}
