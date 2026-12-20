package io.github.upperpanda1.urltoolbox.core.url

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
    fun extract_manyUrls_capsAtTwenty() {
        val text = (1..30).joinToString(" ") { "https://ex$it.com" }
        UrlExtractor.extract(text) shouldHaveSize 20
    }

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
}
