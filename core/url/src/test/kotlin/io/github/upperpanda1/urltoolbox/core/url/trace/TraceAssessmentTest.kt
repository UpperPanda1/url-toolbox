package io.github.upperpanda1.urltoolbox.core.url.trace

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class TraceAssessmentTest {
    private val inspector = UrlEngineFactory.create()

    private fun hops(vararg urls: String) =
        urls.mapIndexed { i, url -> Hop(url, 301, if (i < urls.lastIndex) LeftBy.REDIRECT else null) }

    private fun assess(
        stop: TraceStop,
        vararg urls: String,
    ) = TraceResult(hops(*urls), stop).assess(inspector)

    @Test
    fun assess_cleanHttpsChain_isNoWarningsFound() {
        val result = assess(TraceStop.Destination, "https://bit.ly/abc", "https://www.example.com/page")

        result.verdict shouldBe Verdict.SAFE
        result.destination shouldBe "https://www.example.com/page"
        result.hopInspections.size shouldBe 2
    }

    @Test
    fun assess_downgradeToPlainHttp_isCautionNotDanger() {
        val result = assess(TraceStop.Destination, "https://bit.ly/abc", "http://www.example.com/")

        result.findings.map { it.kind } shouldContain FindingKind.HTTPS_DOWNGRADE
        result.findings.single { it.kind == FindingKind.HTTPS_DOWNGRADE }.evidence shouldBe "bit.ly → www.example.com"
        result.verdict shouldBe Verdict.CAUTION
    }

    @Test
    fun assess_lookalikeInsideTheChain_isDanger() {
        val result =
            assess(TraceStop.Destination, "https://bit.ly/abc", "https://paypa1.com/x", "https://www.example.com/")

        result.findings.map { it.kind } shouldContain FindingKind.CONFUSABLE_LOOKALIKE
        result.verdict shouldBe Verdict.DANGER
    }

    @Test
    fun assess_tlsProblem_isCautionWithTheHost() {
        val result = assess(TraceStop.TlsProblem, "https://bit.ly/abc", "https://broken.example.com/")

        result.findings.single { it.kind == FindingKind.TLS_PROBLEM }.evidence shouldBe "broken.example.com"
        result.verdict shouldBe Verdict.CAUTION
        result.destination.shouldBeNull()
    }

    @Test
    fun assess_stoppedEarly_isNeverSafe() {
        for (stop in listOf(TraceStop.StoppedBySite, TraceStop.Failed(FailReason.TIMEOUT), TraceStop.BrokenRedirect)) {
            assess(stop, "https://bit.ly/abc").verdict shouldBe Verdict.LOOKS_OKAY
        }
    }

    @Test
    fun assess_serverError_isTheDestinationButNotSafe() {
        val result = assess(TraceStop.ServerAnswered(404), "https://bit.ly/abc", "https://www.example.com/gone")

        result.destination shouldBe "https://www.example.com/gone"
        result.verdict shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun assess_privateAddressByName_addsTheFinding() {
        val result =
            assess(
                TraceStop.PrivateAddress("intranet.example.com"),
                "https://bit.ly/a",
                "https://intranet.example.com/",
            )

        result.findings.single { it.kind == FindingKind.PRIVATE_ADDRESS }.evidence shouldBe "intranet.example.com"
        result.verdict shouldBe Verdict.CAUTION
    }

    @Test
    fun assess_privateLiteral_isFlaggedOnce() {
        val result = assess(TraceStop.PrivateAddress("192.168.1.1"), "https://bit.ly/a", "http://192.168.1.1/")

        result.findings.count { it.kind == FindingKind.PRIVATE_ADDRESS } shouldBe 1
    }

    @Test
    fun assess_redirectToJavascript_isDanger() {
        val result = assess(TraceStop.NonWebTarget("javascript:alert(1)"), "https://bit.ly/a")

        result.findings.single { it.kind == FindingKind.NON_HTTP_SCHEME }.severity shouldBe Severity.DANGER
        result.verdict shouldBe Verdict.DANGER
    }

    @Test
    fun assess_loopAndTooMany_areCautions() {
        assess(TraceStop.Loop, "https://a.example.com/", "https://b.example.com/").run {
            findings.map { it.kind } shouldContain FindingKind.REDIRECT_LOOP
            verdict shouldBe Verdict.CAUTION
        }
        assess(TraceStop.TooManyRedirects, "https://a.example.com/").run {
            findings.map { it.kind } shouldContain FindingKind.TOO_MANY_REDIRECTS
            verdict shouldBe Verdict.CAUTION
        }
    }

    @Test
    fun assess_findings_mostSevereFirstWithoutDuplicates() {
        val result = assess(TraceStop.Destination, "https://bit.ly/a", "https://bit.ly/b", "https://paypa1.com/")

        result.findings.first().severity shouldBe Severity.DANGER
        result.findings.count { it.kind == FindingKind.KNOWN_SHORTENER } shouldBe 1
        result.findings.map { it.kind } shouldNotContain FindingKind.HTTPS_DOWNGRADE
    }

    @Test
    fun assess_stoppedBeforeAnyHopFinished_learnsNothing() {
        // The budget ran out during the first request: no hop, so no reason to warn about transport.
        val result = assess(stop = TraceStop.Failed(FailReason.TIMEOUT))

        result.verdict shouldBe Verdict.LOOKS_OKAY
        result.destination shouldBe null
    }

    @Test
    fun assess_endingOnTheShortenersOwnPage_isUnknownWithNoDestination() {
        for (stop in listOf(TraceStop.Destination, TraceStop.ServerAnswered(404))) {
            val result = assess(stop, "https://tinyurl.com/abc")

            result.verdict shouldBe Verdict.UNKNOWN
            result.destination.shouldBeNull()
            result.findings.map { it.kind } shouldContain FindingKind.KNOWN_SHORTENER
        }
    }

    @Test
    fun assess_shortenerThenItsTarget_isStillClean() {
        assess(TraceStop.Destination, "https://t.co/a", "https://bit.ly/b", "https://www.example.com/").verdict shouldBe
            Verdict.SAFE
    }

    @Test
    fun assess_scriptRedirect_isUnknownAndSaysSo() {
        val result = assess(TraceStop.ScriptRedirect, "https://bit.ly/abc", "https://www.example.com/go")

        result.verdict shouldBe Verdict.UNKNOWN
        result.destination.shouldBeNull()
        result.findings.map { it.kind } shouldContain FindingKind.SCRIPT_REDIRECT
    }

    @Test
    fun assess_needsCookies_reachesTheSiteWithoutAWarning() {
        val result = assess(TraceStop.NeedsCookies, "https://bit.ly/abc", "https://www.example.com/")

        result.verdict shouldBe Verdict.LOOKS_OKAY
        result.destination shouldBe "https://www.example.com/"
    }

    /** A page cut off at the read limit may still send the browser on, so it can't earn the best verdict. */
    @Test
    fun assess_pageNotFullyRead_isNotNoWarningsFound() {
        val hops = listOf(Hop("https://bit.ly/abc", 301, LeftBy.REDIRECT), Hop("https://www.example.com/", 200))

        TraceResult(hops, TraceStop.Destination, mayHideMore = true).assess(inspector).verdict shouldBe
            Verdict.LOOKS_OKAY
        TraceResult(hops, TraceStop.Destination).assess(inspector).verdict shouldBe Verdict.SAFE
    }
}
