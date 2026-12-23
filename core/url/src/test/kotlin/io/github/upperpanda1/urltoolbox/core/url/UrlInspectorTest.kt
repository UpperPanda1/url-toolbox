package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.analyze.Analyzer
import io.github.upperpanda1.urltoolbox.core.url.clean.BundledRules
import io.github.upperpanda1.urltoolbox.core.url.clean.UrlCleaner
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.codepoints
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.net.URLEncoder
import kotlin.system.measureNanoTime

class UrlInspectorTest {
    private val inspector = UrlEngineFactory.create()

    @Test
    fun inspect_trackedAmazonLink_cleanedAndLooksOkay() {
        val result = inspector.inspectOffline("Look https://www.amazon.com/dp/B000?tag=me-20&utm_source=x")

        result.cleanedUrl shouldBe "https://www.amazon.com/dp/B000"
        result.removedParams.map { it.name } shouldBe listOf("tag", "utm_source")
        result.registrableDomain shouldBe "amazon.com"
        result.verdict shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun inspect_putBack_keepsTheNamedParameter() {
        val result =
            inspector.inspectOffline(
                "https://www.amazon.com/dp/B000?tag=me-20&utm_source=x",
                keep = setOf("tag"),
            )

        result.cleanedUrl shouldBe "https://www.amazon.com/dp/B000?tag=me-20"
        result.removedParams.map { it.name } shouldBe listOf("utm_source")
    }

    @Test
    fun inspect_javascriptScheme_isDanger() {
        val result = inspector.inspectOffline("javascript:alert(1)")

        result.verdict shouldBe Verdict.DANGER
        result.findings.map { it.kind } shouldBe listOf(FindingKind.NON_HTTP_SCHEME)
        result.cleanedUrl.shouldBeNull()
    }

    @Test
    fun inspect_mailto_isInfoAndLooksOkay() {
        val result = inspector.inspectOffline("mailto:someone@example.com")

        result.findings.single().severity shouldBe Severity.INFO
        result.verdict shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun inspect_googleRedirectToLookalike_flagsDestination() {
        val target = URLEncoder.encode("https://раураl.com/login", "UTF-8")
        val result = inspector.inspectOffline("https://www.google.com/url?q=$target&sa=D")

        result.findings.map { it.kind } shouldContain FindingKind.CONFUSABLE_LOOKALIKE
        result.unwrappedFrom.shouldNotBeNull()
        result.verdict shouldBe Verdict.DANGER
        result.unicodeHost shouldBe "раураl.com"
    }

    @Test
    fun inspect_noUrl_returnsNullUrlAndVerdict() {
        val result = inspector.inspectOffline("hello")

        result.url.shouldBeNull()
        result.verdict.shouldBeNull()
        result.findings.shouldBeEmpty()
        result.input shouldBe "hello"
    }

    @Test
    fun inspect_schemeLess_assumesHttpsAndNoPlainHttp() {
        val result = inspector.inspectOffline("www.example.org/page")

        result.assumedScheme shouldBe true
        result.url shouldBe "https://www.example.org/page"
        result.findings.map { it.kind } shouldNotContain FindingKind.PLAIN_HTTP
        result.verdict shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun inspect_plainHttpLookalike_isDanger() {
        inspector.inspectOffline("http://paypa1.com/login").verdict shouldBe Verdict.DANGER
    }

    @Test
    fun inspect_hiddenCharacterInOriginal_isCaughtThoughCleaningNormalises() {
        val result = inspector.inspectOffline("https://pay\u200Bpal.com/")

        result.findings.map { it.kind } shouldContain FindingKind.INVISIBLE_OR_BIDI_CHARS
        result.verdict shouldBe Verdict.DANGER
    }

    @Test
    fun inspect_findings_orderedMostSevereFirst() {
        // The port (information) is found before the lookalike (danger); the list must still lead with danger.
        val result = inspector.inspectOffline("https://paypa1.com:8443/")

        result.findings.map { it.kind } shouldBe listOf(FindingKind.CONFUSABLE_LOOKALIKE, FindingKind.NON_STANDARD_PORT)
    }

    @Test
    fun inspect_plainHttpOnPrivateIp_isCaution() {
        // A router or printer: plain http is normal there, so it adds nothing to the private-address caution.
        inspector.inspectOffline("http://192.168.1.1:8080/").verdict shouldBe Verdict.CAUTION
    }

    @Test
    fun inspect_shortener_isUnknownWithInfo() {
        val result = inspector.inspectOffline("https://bit.ly/abc")

        result.findings.map { it.kind } shouldBe listOf(FindingKind.KNOWN_SHORTENER)
        result.verdict shouldBe Verdict.UNKNOWN
    }

    @Test
    fun inspect_firstOfSeveralLinks_isInspected() {
        inspector.inspectOffline("see https://a.example.com and https://b.example.com").url shouldBe
            "https://a.example.com/"
    }

    @Test
    fun inspect_hugeInput_isTruncatedNotSlow() {
        inspector.inspectOffline("https://ex.com/")
        val input = "https://ex.com/?" + "a=1&".repeat(5_000)

        val nanos = measureNanoTime { inspector.inspectOffline(input).url.shouldNotBeNull() }

        (nanos / 1_000_000L) shouldBeLessThan 200L
    }

    @Test
    fun inspect_longTrackedLink_reportsLengthOnce() {
        val result = inspector.inspectOffline("https://example.com/" + "a".repeat(250) + "?utm_source=x")

        result.findings.count { it.kind == FindingKind.VERY_LONG_URL } shouldBe 1
    }

    @Test
    fun inspect_redirectWithUnreadableTarget_isCaution() {
        val result = inspector.inspectOffline("https://www.google.com/pagead?adurl=%2F%2Fevil.com%2Fx")

        result.findings.map { it.kind } shouldContain FindingKind.UNREADABLE_REDIRECT
        result.verdict shouldBe Verdict.CAUTION
    }

    @Test
    fun inspect_redirectHidingUserinfoUnderSecondEncoding_isNotOkay() {
        val result = inspector.inspectOffline("https://www.google.com/url?q=https%3A%2F%2Fpaypal.com%25%32%46@evil.com")

        result.registrableDomain shouldBe "evil.com"
        // The %2F in the destination's address is only visible on the unwrapped link, not the wrapper.
        result.findings.map { it.kind } shouldContain FindingKind.ENCODED_HOST_OR_PATH_TRICKS
        result.verdict shouldBe Verdict.DANGER
    }

    @Test
    fun inspect_analyzerThrows_returnsCautionInsteadOfCrashing() {
        val broken =
            object : Analyzer {
                override fun analyze(url: ParsedHttpUrl): List<Finding> = error("boom")
            }
        val result = UrlInspector(UrlCleaner(BundledRules.load()), listOf(broken)).inspectOffline("https://ex.com/")

        result.url shouldBe "https://ex.com/"
        result.findings.map { it.kind } shouldBe listOf(FindingKind.CHECK_INCOMPLETE)
        result.verdict shouldBe Verdict.CAUTION
    }

    /** When the suffix list can't be read, the check fails before the link is parsed; the screen still needs a link. */
    @Test
    fun incomplete_beforeTheLinkWasParsed_stillNamesIt() {
        val result = incomplete("see https://ex.com/a", "https://ex.com/a", null)

        result.url shouldBe "https://ex.com/a"
        result.matchedText shouldBe "https://ex.com/a"
        result.verdict shouldBe Verdict.CAUTION
    }

    @Test
    fun inspect_hostWithThousandsOfLabels_doesNotThrowOrStall() {
        val input = "https://" + "a.".repeat(4_000) + "example.com/?utm_source=x"

        val nanos = measureNanoTime { inspector.inspectOffline(input) }

        (nanos / 1_000_000L) shouldBeLessThan 1_000L
    }

    @Test
    fun inspect_hostileText_neverThrows() {
        runBlocking { checkNeverThrows() }
    }

    private suspend fun checkNeverThrows() {
        val anyText = Arb.string(0..400, Arb.codepoints())
        val urlish =
            Arb.bind(
                Arb.element("https://", "http://", "HTTPS://", "javascript:", "//", "www.", ""),
                Arb.string(0..200, Arb.codepoints()),
                Arb.element(".com", ".co.uk", "/", "?q=%25%32%46", "%F0%9D%90", "#\u202E", ""),
            ) { a, b, c -> a + b + c }
        val manyLabels = Arb.int(1..3_000).map { n -> "https://" + "x-1.".repeat(n) + "com/" }
        checkAll(2_000, Arb.choice(anyText, urlish, manyLabels)) { text ->
            inspector.inspectOffline(text)
        }
    }

    @Test
    fun inspect_isIdempotent() {
        runBlocking { checkIdempotent() }
    }

    private suspend fun checkIdempotent() {
        val hosts =
            Arb.element(
                "example.com",
                "www.amazon.com",
                "shop.example.co.uk",
                "раураl.com",
                "bit.ly",
                "192.168.1.1",
            )
        val params = Arb.element("id=7", "utm_source=x", "q=a%20b", "fbclid=abc", "tag=me-20", "page=2", "ref_=x")
        val urls =
            Arb.bind(hosts, Arb.list(params, 0..4), Arb.element("/", "/p", "/a/b")) { host, ps, path ->
                "https://$host$path" + if (ps.isEmpty()) "" else ps.joinToString("&", prefix = "?")
            }
        checkAll(1_000, urls) { url ->
            val once = inspector.inspectOffline(url).cleanedUrl!!
            inspector.inspectOffline(once).cleanedUrl shouldBe once
        }
    }

    @Test
    fun inspectAll_badLinkAfterAGoodOne_comesFirst() {
        val all = inspector.inspectAll("https://www.google.com/ then https://paypa1.com/login")

        all.map { it.url } shouldBe listOf("https://paypa1.com/login", "https://www.google.com/")
        all.map { it.verdict } shouldBe listOf(Verdict.DANGER, Verdict.LOOKS_OKAY)
    }

    @Test
    fun inspectAll_sameVerdict_writtenSchemesFirstThenTextOrder() {
        inspector.inspectAll("ok.so https://b.example.com https://a.example.com").map { it.url } shouldBe
            listOf("https://b.example.com/", "https://a.example.com/", "https://ok.so/")
    }

    @Test
    fun inspectAll_repeatedAndMissingLinks() {
        inspector.inspectAll("https://a.example.com https://a.example.com/") shouldHaveSize 1
        inspector.inspectAll("nothing here") shouldBe emptyList()
    }

    @Test
    fun inspectAll_matchedText_isTheLinkAsWritten() {
        inspector.inspectAll("see https://Example.com?utm_source=x, ok").single().matchedText shouldBe
            "https://Example.com?utm_source=x"
    }

    @Test
    fun inspectUrl_commaAndQuotesInsideTheLink_areNotCut() {
        val url = "https://a.example.com/x,https://paypa1.com/"

        inspector.inspectUrl(url).url shouldBe url
        inspector.inspectAll(url) shouldHaveSize 2
        inspector.inspectUrl("not a link").url shouldBe null
    }

    /** ClearURLs' Google rule matches `google.` on any domain; the wrapper must be the real one to be believed. */
    @Test
    fun inspect_fakeRedirectWrapper_isJudgedItself() {
        for (url in listOf(
            "https://google.evil.example/url?q=https://www.paypal.com/",
            "https://google.xyz/url?q=https://www.paypal.com/",
        )) {
            val result = inspector.inspectOffline(url)

            result.cleanedUrl shouldBe url
            result.unwrappedFrom shouldBe null
            (result.verdict!! >= Verdict.CAUTION) shouldBe true
        }
        inspector.inspectOffline("https://www.google.co.ke/url?q=https://www.paypal.com/").cleanedUrl shouldBe
            "https://www.paypal.com/"
    }

    @Test
    fun inspectAll_badLinkAfterManyGoodOnes_isStillFirst() {
        val many = (1..60).joinToString(" ") { "https://site$it.example.com/" }
        inspector.inspectAll("$many https://paypa1.com/login").first().url shouldBe "https://paypa1.com/login"
    }

    @Test
    fun readsAllOf_longTextOrTooManyLinks_isFalse() {
        UrlInspector.readsAllOf("a short text https://example.com") shouldBe true
        UrlInspector.readsAllOf("x".repeat(MAX_INPUT_CHARS + 1)) shouldBe false
        UrlInspector.readsAllOf((0..MAX_CANDIDATES).joinToString(" ") { "https://ex$it.com" }) shouldBe false
    }

    /** `java.net.URI` gives up on these, which browsers and OkHttp open. */
    @Test
    fun webHostOf_charactersJavaRejects_stillHasAHost() {
        webHostOf("https://bit.ly/x?a=1|2") shouldBe "bit.ly"
        webHostOf("https://bit.ly/x?d=50%") shouldBe "bit.ly"
        webHostOf("https://secure_login.example.com/{a}") shouldBe "secure_login.example.com"
        webHostOf("mailto:a@example.com") shouldBe null
    }
}
