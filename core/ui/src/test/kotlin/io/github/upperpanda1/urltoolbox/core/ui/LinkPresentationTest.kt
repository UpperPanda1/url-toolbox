package io.github.upperpanda1.urltoolbox.core.ui

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The pure part of a checked link: what the card, the buttons and the reasons show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class LinkPresentationTest {
    // Lazy: building the engine reads the suffix list, which needs OkHttp initialised first.
    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = initOkHttpForTests()

    private fun present(
        text: String,
        trace: TraceAssessment? = null,
    ) = present(engine.inspectOffline(text), trace)

    private fun done(
        vararg hops: Pair<String, Int?>,
        stop: TraceStop = TraceStop.Destination,
    ) = TraceResult(hops.map { (url, status) -> Hop(url, status, LeftBy.REDIRECT) }, stop).assess(engine)

    @Test
    fun present_webLink_actsOnTheCleanedLink() {
        val view = present("https://shop.example.co.uk/deal?id=1&utm_source=mail")

        view.cardUrl shouldBe "https://shop.example.co.uk/deal?id=1&utm_source=mail"
        view.cardDomain shouldBe "example.co.uk"
        view.actionLink shouldBe "https://shop.example.co.uk/deal?id=1"
        view.context.shouldBeNull()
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

        view.cardUrl shouldBe "https://example.org/p"
        view.cardDomain shouldBe "example.org"
        view.unwrappedFromHost shouldBe "www.google.com"
        view.actionLink shouldBe "https://example.org/p"
    }

    @Test
    fun present_safeNonWebLink_canOnlyBeCopied() {
        val view = present("mailto:someone@example.com")

        view.nonWeb shouldBe NonWeb(scheme = "mailto", dangerous = false)
        // Nothing was checked, so neither the green card nor a warning.
        view.verdict shouldBe Verdict.UNKNOWN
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
        view.cardUrl shouldBe "https://www.example.org/p?utm_source=x"
        view.cardDomain shouldBe "example.org"
        // Open goes straight to the cleaned destination, skipping the short link's own redirect.
        view.actionLink shouldBe "https://www.example.org/p"
        view.reasons.map { it.finding.kind } shouldNotContain FindingKind.KNOWN_SHORTENER
    }

    @Test
    fun present_traceStoppedEarly_neverImprovesTheOfflineVerdict() {
        val trace = done("https://bit.ly/abc" to null, stop = TraceStop.Failed(FailReason.OFFLINE))

        val view = present("https://bit.ly/abc", trace)

        view.verdict shouldBe Verdict.UNKNOWN
        view.cardUrl shouldBe "https://bit.ly/abc"
        view.actionLink shouldBe "https://bit.ly/abc"
        view.context shouldBe CardContext.HidesDestination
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

    @Test
    fun present_shortLink_saysItHidesWhereItGoes() {
        val view = present("https://bit.ly/abc?utm_source=x")

        view.verdict shouldBe Verdict.UNKNOWN
        view.context shouldBe CardContext.HidesDestination
        view.open shouldBe OpenAction.OpenAnyway
        // The card says it already.
        view.reasons.shouldBeEmpty()
        view.traceHost shouldBe "bit.ly"
    }

    @Test
    fun present_shortLinkWithAWarning_keepsTheShortLinkReason() {
        val view = present("http://bit.ly/abc")

        view.verdict shouldBe Verdict.CAUTION
        view.reasons.map { it.finding.kind } shouldContain FindingKind.KNOWN_SHORTENER
    }

    @Test
    fun present_traceEndsOnAPageThatHidesTheRest_saysSo() {
        for (trace in listOf(
            done("https://bit.ly/abc" to 200),
            done("https://bit.ly/abc" to 301, "https://www.example.org/go" to 200, stop = TraceStop.ScriptRedirect),
        )) {
            val view = present("https://bit.ly/abc", trace)

            view.verdict shouldBe Verdict.UNKNOWN
            view.context shouldBe CardContext.MaySendOn
            view.cardUrl shouldBe "https://bit.ly/abc"
            view.reasons.shouldBeEmpty()
        }
    }

    @Test
    fun present_deadShortLink_isNotADestination() {
        val view =
            present("https://bit.ly/gone", done("https://bit.ly/gone" to 404, stop = TraceStop.ServerAnswered(404)))

        view.verdict shouldBe Verdict.UNKNOWN
        view.context shouldBe CardContext.HidesDestination
    }

    @Test
    fun present_homeNetwork_leadsWithThatAndOffersNoTrace() {
        val view = present("http://192.168.1.1/")

        view.verdict shouldBe Verdict.CAUTION
        // A number is how routers are reached, so it isn't held against them.
        view.reasons.map { it.finding.kind } shouldBe listOf(FindingKind.PRIVATE_ADDRESS, FindingKind.PLAIN_HTTP)
        // The tracer never contacts private addresses.
        view.traceHost.shouldBeNull()
    }

    @Test
    fun present_brandWithAFakeEnding_givesOneReason() {
        present("https://usps.com-trackgst.top/us").reasons.map { it.finding.kind } shouldBe
            listOf(FindingKind.BRAND_IN_SUBDOMAIN)
        present("https://shop.com-pay.top/").reasons.map { it.finding.kind } shouldBe listOf(FindingKind.FAKE_ENDING)
    }

    @Test
    fun present_oddCharactersInTheLink_canStillBeTraced() {
        for (link in listOf("https://bit.ly/x?a=1|2", "https://bit.ly/x?d=50%")) {
            present(link).traceHost shouldBe "bit.ly"
        }

        val wrapped = present("https://l.facebook.com/l.php?u=https%3A%2F%2Fexample.org%2F&h=a|b")
        wrapped.unwrappedFromHost shouldBe "l.facebook.com"
    }

    /** The engine can fail before it has parsed the link: no host, no cleaned link, only what was written. */
    @Test
    fun present_checkThatFailedAtOnce_saysItIsIncomplete() {
        val failed =
            engine.inspectUrl("https://example.com/").copy(
                cleanedUrl = null,
                registrableDomain = null,
                unicodeHost = null,
                findings = listOf(Finding(FindingKind.CHECK_INCOMPLETE, Severity.CAUTION, "")),
                verdict = Verdict.CAUTION,
            )

        val view = present(failed)

        view.verdict shouldBe Verdict.CAUTION
        view.context shouldBe CardContext.Incomplete
        view.actionLink shouldBe "https://example.com/"
        view.traceHost.shouldBeNull()
    }

    /** Never offered where it can't work: a short link, the home network, something that isn't a web link. */
    @Test
    fun shortenBlock_whatNoServiceCanShorten() {
        fun block(link: String) = engine.inspectUrl(link).shortenBlock()

        block("https://bit.ly/3xYz") shouldBe ShortenBlock.AlreadyShort
        block("https://is.gd/abcde") shouldBe ShortenBlock.AlreadyShort
        block("http://192.168.1.1/") shouldBe ShortenBlock.HomeNetwork
        block("http://printer.local/status") shouldBe ShortenBlock.HomeNetwork
        block("mailto:ada@example.com") shouldBe ShortenBlock.NotWeb
        block("javascript:alert(1)") shouldBe ShortenBlock.NotWeb
        block("https://bit.ly/").shouldBeNull()
        block("https://www.example.org/lemon").shouldBeNull()
        block("https://paypa1.com/login").shouldBeNull()
    }

    @Test
    fun present_shortenLink_isTheLinkTheCardOpens() {
        present("https://example.org/a?utm_source=x").shortenLink shouldBe "https://example.org/a"
        present("https://bit.ly/3xYz").shortenLink.shouldBeNull()
        present("http://192.168.1.1/").shortenLink.shouldBeNull()
        present("mailto:ada@example.com").shortenLink.shouldBeNull()
    }

    @Test
    fun present_shortenLinkAfterATrace_isTheDestination() {
        val short = "https://bit.ly/3xYz"

        present(short, done(short to 301, "https://example.org/p?utm_source=x" to 200)).shortenLink shouldBe
            "https://example.org/p"
        present(short, done(short to 301, stop = TraceStop.ScriptRedirect)).shortenLink.shouldBeNull()
        present(short, done(short to 301, "https://t.co/abc" to 200)).shortenLink.shouldBeNull()
    }
}
