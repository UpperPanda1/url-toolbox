package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.net.URLEncoder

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
    fun inspect_plainHttpOnPrivateIp_isDanger() {
        // Plain http and an IP host are cautions from two families, which together make danger.
        inspector.inspectOffline("http://192.168.1.1:8080/").verdict shouldBe Verdict.DANGER
    }

    @Test
    fun inspect_shortener_looksOkayWithInfo() {
        val result = inspector.inspectOffline("https://bit.ly/abc")

        result.findings.map { it.kind } shouldBe listOf(FindingKind.KNOWN_SHORTENER)
        result.verdict shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun inspect_firstOfSeveralLinks_isInspected() {
        inspector.inspectOffline("see https://a.example.com and https://b.example.com").url shouldBe
            "https://a.example.com/"
    }

    @Test
    fun inspect_hugeInput_isTruncatedNotSlow() {
        val result = inspector.inspectOffline("https://ex.com/?" + "a=1&".repeat(5_000))

        result.url.shouldNotBeNull()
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
}
