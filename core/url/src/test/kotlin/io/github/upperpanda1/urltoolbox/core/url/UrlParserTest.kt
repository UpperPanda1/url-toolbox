package io.github.upperpanda1.urltoolbox.core.url

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.net.IDN

class UrlParserTest {
    private fun http(candidate: String): ParsedHttpUrl =
        UrlParser.parse(candidate).shouldBeInstanceOf<ParseResult.Http>().url

    @Test
    fun parse_schemeLess_assumesHttps() {
        val url = http("example.com/login")
        url.scheme shouldBe "https"
        url.assumedScheme shouldBe true
        url.path shouldBe "/login"
    }

    @Test
    fun parse_explicitHttp_keepsSchemeAndDoesNotAssume() {
        val url = http("http://example.com")
        url.scheme shouldBe "http"
        url.assumedScheme shouldBe false
    }

    @Test
    fun parse_idnHost_exposesBothForms() {
        val url = http("https://раураl.com")
        url.asciiHost shouldBe IDN.toASCII("раураl.com")
        url.asciiHost shouldBe "xn--l-7sba6dbr.com"
        url.unicodeHost shouldBe "раураl.com"
    }

    @Test
    fun parse_uppercaseAndTrailingDot_normalised() {
        val url = http("HTTPS://PAYPAL.COM./x")
        url.asciiHost shouldBe "paypal.com"
        url.registrableDomain shouldBe "paypal.com"
    }

    @Test
    fun parse_coUk_registrableDomain() {
        http("https://login.bank.co.uk").registrableDomain shouldBe "bank.co.uk"
    }

    @Test
    fun parse_ipAddress_hasNoRegistrableDomain() {
        http("http://192.168.1.1/").registrableDomain.shouldBeNull()
    }

    @Test
    fun parse_mailto_returnsOther() {
        UrlParser.parse("mailto:a@b.c") shouldBe ParseResult.Other("mailto", "mailto:a@b.c")
    }

    @Test
    fun parse_javascriptUppercase_returnsLowercaseScheme() {
        UrlParser.parse("JavaScript:alert(1)") shouldBe ParseResult.Other("javascript", "JavaScript:alert(1)")
    }

    @Test
    fun parse_schemeLessWithPort_isHttpNotAScheme() {
        val url = http("example.com:8080/x")
        url.port shouldBe 8080
        url.isDefaultPort shouldBe false
        url.assumedScheme shouldBe true
    }

    @Test
    fun parse_garbage_returnsInvalid() {
        UrlParser.parse("http://") shouldBe ParseResult.Invalid
        UrlParser.parse("") shouldBe ParseResult.Invalid
        UrlParser.parse("   ") shouldBe ParseResult.Invalid
        UrlParser.parse("not a link") shouldBe ParseResult.Invalid
    }

    @Test
    fun parse_wrappers_strippedOnce() {
        http("<https://ex.com/a>").path shouldBe "/a"
        http("\"https://ex.com/b\"").path shouldBe "/b"
    }

    @Test
    fun parse_userInfo_exposed() {
        http("https://paypal.com@evil.tld/").userInfo shouldBe "paypal.com"
        http("https://user:pw@ex.com/").userInfo shouldBe "user:pw"
        http("https://ex.com/").userInfo.shouldBeNull()
    }

    @Test
    fun parse_queryAndFragment_keptAsWritten() {
        val url = http("https://ex.com/p?a=1&b=%20x&flag#frag=1")
        url.query shouldBe listOf("a" to "1", "b" to "%20x", "flag" to null)
        url.fragment shouldBe "frag=1"
    }

    @Test
    fun parse_defaultPort_isDefault() {
        http("https://ex.com:443/").isDefaultPort shouldBe true
        http("http://ex.com/").port shouldBe 80
    }

    @Test
    fun parse_rawKeepsInvisibleCharacters() {
        val raw = "https://pay\u200Bpal.com/"
        http(raw).raw shouldBe raw
    }

    @Test
    fun parse_toUrlString_roundTrips() {
        http("https://ex.com/a?b=1#c").toUrlString() shouldBe "https://ex.com/a?b=1#c"
        http("example.com").toUrlString() shouldBe "https://example.com/"
    }
}
