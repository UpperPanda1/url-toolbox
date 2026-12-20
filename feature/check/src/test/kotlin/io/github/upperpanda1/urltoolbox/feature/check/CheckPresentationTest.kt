package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The pure part of the Check screen: what the card, the actions and the reasons show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CheckPresentationTest {
    // Lazy: building the engine reads the suffix list, which needs OkHttp initialised first.
    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = initOkHttpForTests()

    private fun present(
        text: String,
        trace: TraceState = TraceState.Idle,
    ) = present(engine.inspectOffline(text), trace)

    private fun done(
        vararg hops: Pair<String, Int?>,
        stop: TraceStop = TraceStop.Destination,
    ) = TraceState.Done(
        TraceResult(hops.map { (url, status) -> Hop(url, status, LeftBy.REDIRECT) }, stop).assess(engine),
        viaProxy = false,
    )

    @Test
    fun present_webLink_actsOnTheCleanedLink() {
        val view = present("https://shop.example.co.uk/deal?id=1&utm_source=mail")

        view.cardUrl shouldBe "https://shop.example.co.uk/deal?id=1&utm_source=mail"
        view.cardDomain shouldBe "example.co.uk"
        view.actionLink shouldBe "https://shop.example.co.uk/deal?id=1"
        view.goesTo.shouldBeNull()
        view.open shouldBe OpenAction.Open
        view.traceHost shouldBe "shop.example.co.uk"
        view.removed.map { it.name } shouldBe listOf("utm_source")
    }

    @Test
    fun present_cautionOrDanger_offersOpenAnyway() {
        present("http://example.com/").open shouldBe OpenAction.OpenAnyway
        present("https://paypa1.com/login").verdict shouldBe Verdict.DANGER
        present("https://paypa1.com/login").open shouldBe OpenAction.OpenAnyway
    }

    @Test
    fun present_unwrappedRedirect_showsWhereItGoes() {
        val view = present("https://www.google.com/url?q=https://example.org/p&sa=D")

        view.goesTo shouldBe "https://example.org/p"
        view.goesToDomain shouldBe "example.org"
        view.unwrappedFromHost shouldBe "www.google.com"
        view.actionLink shouldBe "https://example.org/p"
    }

    @Test
    fun present_safeNonWebLink_canOnlyBeCopied() {
        val view = present("mailto:someone@example.com")

        view.nonWeb shouldBe NonWeb(scheme = "mailto", dangerous = false)
        view.open shouldBe OpenAction.None
        view.traceHost.shouldBeNull()
        view.actionLink shouldBe "mailto:someone@example.com"
    }

    @Test
    fun present_dangerousNonWebLink_isDangerAndNeverOpens() {
        val view = present("javascript:alert(1)")

        view.verdict shouldBe Verdict.DANGER
        view.nonWeb shouldBe NonWeb(scheme = "javascript", dangerous = true)
        view.open shouldBe OpenAction.None
    }

    @Test
    fun present_tracedToADestination_takesTheDestinationsVerdictAndLink() {
        val trace = done("https://bit.ly/abc" to 301, "https://www.example.org/p?utm_source=x" to 200)

        val view = present("https://bit.ly/abc", trace)

        view.verdict shouldBe Verdict.SAFE
        view.goesTo shouldBe "https://www.example.org/p?utm_source=x"
        view.goesToDomain shouldBe "example.org"
        // Open goes straight to the cleaned destination, skipping the short link's own redirect.
        view.actionLink shouldBe "https://www.example.org/p"
        view.reasons.map { it.finding.kind } shouldNotContain FindingKind.KNOWN_SHORTENER
    }

    @Test
    fun present_traceStoppedEarly_neverImprovesTheOfflineVerdict() {
        val trace = done("https://bit.ly/abc" to null, stop = TraceStop.Failed(FailReason.OFFLINE))

        val view = present("https://bit.ly/abc", trace)

        view.verdict shouldBe Verdict.LOOKS_OKAY
        view.goesTo.shouldBeNull()
        view.actionLink shouldBe "https://bit.ly/abc"
        // Not traced to a page, so tracing is still the advice.
        view.reasons.map { it.finding.kind } shouldContain FindingKind.KNOWN_SHORTENER
    }

    @Test
    fun present_traceStoppedOnAWarning_makesTheVerdictWorse() {
        val trace = done("https://bit.ly/abc" to null, stop = TraceStop.TlsProblem)

        val view = present("https://bit.ly/abc", trace)

        view.verdict shouldBe Verdict.CAUTION
        view.reasons.map { it.finding.kind } shouldContain FindingKind.TLS_PROBLEM
    }

    @Test
    fun present_findings_areMostSeriousFirstWithoutRepeats() {
        val trace = done("http://bit.ly/abc" to 301, "http://example.org/" to 200)

        val kinds = present("http://bit.ly/abc", trace).reasons.map { it.finding.kind }

        kinds.toSet().size shouldBe kinds.size
        kinds.first() shouldBe FindingKind.PLAIN_HTTP
    }

    @Test
    fun present_hopReason_isWordedForTheHopItCameFrom() {
        val trace = done("https://bit.ly/abc" to 301, "https://paypal.login-help.net/" to 200)

        val reason =
            present("https://bit.ly/abc", trace).reasons.single {
                it.finding.kind == FindingKind.BRAND_IN_SUBDOMAIN
            }

        reason.host shouldBe "paypal.login-help.net"
        reason.registrableDomain shouldBe "login-help.net"
    }

    @Test
    fun present_offlineReason_isWordedForTheLinkAsFound() {
        val reason =
            present("https://paypal.login-help.net/").reasons.single {
                it.finding.kind == FindingKind.BRAND_IN_SUBDOMAIN
            }

        reason.host shouldBe "paypal.login-help.net"
        reason.registrableDomain shouldBe "login-help.net"
    }

    @Test
    fun present_tracedToACleanPage_keepsAnOfflineWarning() {
        // The destination can't vouch for the link as found: a lookalike stays a lookalike.
        val view = present("https://paypa1.com/login", done("https://example.org/" to 200))

        view.verdict shouldBe Verdict.DANGER
    }
}
