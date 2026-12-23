package io.github.upperpanda1.urltoolbox.core.url

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Test

class UrlExtractorTest {
    @Test
    fun extract_textWithTwoUrlsAndPunctuation_returnsBothClean() {
        UrlExtractor.extract("(see https://a.com/x). and <https://b.com>") shouldBe
            listOf("https://a.com/x", "https://b.com")
    }

    @Test
    fun extract_schemeLessDomain_returnsCandidate() {
        UrlExtractor.extract("go to www.paypa1.com now") shouldBe listOf("www.paypa1.com")
    }

    @Test
    fun extract_schemeLessDomainWithoutWww_returnsCandidateWhenSuffixIsReal() {
        UrlExtractor.extract("open example.com/login please") shouldBe listOf("example.com/login")
    }

    @Test
    fun extract_fileNamesAndAbbreviations_areNotLinks() {
        UrlExtractor.extract("see notes.txt, e.g. this, or v1.2 and 3.14").shouldBeEmpty()
    }

    @Test
    fun extract_plainText_returnsEmpty() {
        UrlExtractor.extract("hello world").shouldBeEmpty()
        UrlExtractor.extract("").shouldBeEmpty()
    }

    @Test
    fun extract_emailAddress_isNotALink() {
        UrlExtractor.extract("write to someone@example.com").shouldBeEmpty()
    }

    @Test
    fun extract_trailingSentencePunctuation_isDropped() {
        UrlExtractor.extract("Is it https://ex.com/a?b=1, https://ex.com/c! or https://ex.com/d?") shouldBe
            listOf("https://ex.com/a?b=1", "https://ex.com/c", "https://ex.com/d")
    }

    @Test
    fun extract_balancedParenthesesInsideUrl_areKept() {
        UrlExtractor.extract("(https://en.wikipedia.org/wiki/Foo_(bar))") shouldBe
            listOf("https://en.wikipedia.org/wiki/Foo_(bar)")
    }

    @Test
    fun extract_quotedUrl_unquoted() {
        UrlExtractor.extract("link: \"https://ex.com/q\" and 'http://ex.org'") shouldBe
            listOf("https://ex.com/q", "http://ex.org")
    }

    @Test
    fun extract_dangerousAndOtherSchemes_areCandidates() {
        UrlExtractor.extract("javascript:alert(1)") shouldBe listOf("javascript:alert(1)")
        UrlExtractor.extract("mail me: mailto:a@b.co") shouldBe listOf("mailto:a@b.co")
        UrlExtractor.extract("WIFI:S:home;T:WPA;P:pw;;") shouldBe listOf("WIFI:S:home;T:WPA;P:pw;;")
    }

    @Test
    fun extract_invisibleCharactersInsideUrl_arePreserved() {
        // The character analyser needs them, so extraction must not strip them.
        UrlExtractor.extract("https://pay\u200Bpal.com/x") shouldBe listOf("https://pay\u200Bpal.com/x")
    }

    @Test
    fun extract_manyUrls_capsAtTheLimit() {
        val text = (1..MAX_CANDIDATES + 5).joinToString(" ") { "https://ex$it.com" }
        UrlExtractor.extract(text) shouldHaveSize MAX_CANDIDATES
    }

    @Test
    fun extract_labelThatIsAlsoASchemeName_isOnlyALabel() =
        assertExtracts(
            "File:https://ex.com/a.pdf" to listOf("https://ex.com/a.pdf"),
            "Tel:https://ex.com/a" to listOf("https://ex.com/a"),
            // These run or carry the link themselves.
            "javascript:https://ex.com" to listOf("javascript:https://ex.com"),
            "blob:https://ex.com/1" to listOf("blob:https://ex.com/1"),
        )

    @Test
    fun extract_hugeInput_onlyLooksAtTheFirst8192Characters() {
        val text = "x".repeat(9_000) + " https://late.example.com"
        UrlExtractor.extract(text).shouldBeEmpty()
    }

    @Test
    fun extract_ipv4AndIpv6Urls_areCandidates() {
        UrlExtractor.extract("router at http://192.168.1.1/admin or http://[::1]:8080/") shouldBe
            listOf("http://192.168.1.1/admin", "http://[::1]:8080/")
    }

    private fun assertExtracts(vararg cases: Pair<String, List<String>>) =
        cases.forEach { (text, links) -> withClue(text) { UrlExtractor.extract(text) shouldBe links } }

    @Test
    fun extract_linkGluedToText_isFound() =
        assertExtracts(
            "Link:https://ex.com/a" to listOf("https://ex.com/a"),
            "url=https://ex.com/a" to listOf("https://ex.com/a"),
            "\u770B\u8FD9\u91CChttps://ex.com/a" to listOf("https://ex.com/a"),
            "see(https://ex.com/a)" to listOf("https://ex.com/a"),
            "Pay here\u2192https://ex.com/a" to listOf("https://ex.com/a"),
            "view-source:https://ex.com/a" to listOf("https://ex.com/a"),
            "\u0001https://ex.com/a" to listOf("https://ex.com/a"),
        )

    @Test
    fun extract_markup_leavesOnlyTheLink() =
        assertExtracts(
            "[site](https://ex.com/a)" to listOf("https://ex.com/a"),
            "**https://ex.com/a**" to listOf("https://ex.com/a"),
            "`https://ex.com/a`" to listOf("https://ex.com/a"),
            "<a href=\"https://ex.com/a\">click</a>" to listOf("https://ex.com/a"),
            // Without an opening marker the characters belong to the link.
            "https://ex.com/a*" to listOf("https://ex.com/a*"),
            "https://ex.com/a_" to listOf("https://ex.com/a_"),
        )

    @Test
    fun extract_linksWithNoSpaceBetween_areSeparate() =
        assertExtracts(
            "https://a.com,https://b.com" to listOf("https://a.com", "https://b.com"),
            "https://a.com|https://b.com/x" to listOf("https://a.com", "https://b.com/x"),
            "a.com;https://b.com" to listOf("a.com", "https://b.com"),
        )

    @Test
    fun extract_linkInsideALink_staysWhole() =
        assertExtracts(
            "https://web.archive.org/web/2020/https://ex.com/" to
                listOf("https://web.archive.org/web/2020/https://ex.com/"),
            "https://ex.com/?u=https://b.com" to listOf("https://ex.com/?u=https://b.com"),
            "google.com/url?q=https://b.com" to listOf("google.com/url?q=https://b.com"),
            "https://urldefense.com/v3/__https://b.com/a__;!!x" to
                listOf("https://urldefense.com/v3/__https://b.com/a__;!!x"),
            "javascript:open('https://ex.com')" to listOf("javascript:open('https://ex.com')"),
        )

    @Test
    fun extract_fullWidthPunctuation_endsTheLink() =
        assertExtracts(
            "https://ex.com/a\uFF0C\u8C22\u8C22" to listOf("https://ex.com/a"),
            "\u300Chttps://ex.com/a\u300D" to listOf("https://ex.com/a"),
            "https://ex.com/a\u3002\u8C22\u8C22" to listOf("https://ex.com/a"),
            "https://ex.com\u3002\u8C22\u8C22" to listOf("https://ex.com"),
            "https://ex.com\u3002" to listOf("https://ex.com"),
        )

    /** Browsers read the ideographic full stop as a dot, so cutting there would show the wrong site. */
    @Test
    fun extract_ideographicDotInsideTheHost_isKept() =
        assertExtracts(
            "https://paypal.com\u3002evil.com/x" to listOf("https://paypal.com\u3002evil.com/x"),
            "https://ex\u3002com/" to listOf("https://ex\u3002com/"),
        )

    @Test
    fun extract_appLinks_areCandidates() =
        assertExtracts(
            "tg://resolve?domain=x" to listOf("tg://resolve?domain=x"),
            "open whatsapp://send?text=hi now" to listOf("whatsapp://send?text=hi"),
            "hello:world" to emptyList(),
            "12:30" to emptyList(),
        )

    @Test
    fun extract_noBreakAndIdeographicSpaces_separateLinks() =
        assertExtracts(
            "https://a.com\u00A0https://b.com\u3000https://c.com" to
                listOf("https://a.com", "https://b.com", "https://c.com"),
        )
}
