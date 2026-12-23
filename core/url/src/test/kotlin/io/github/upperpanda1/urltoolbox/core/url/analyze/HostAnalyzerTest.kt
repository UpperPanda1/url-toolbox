package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.Test

class HostAnalyzerTest {
    private val analyzer = HostAnalyzer()

    @Test
    fun userInfo_beforeHost_isDanger() =
        analyzer.check(
            FindingKind.USERINFO_DECEPTION,
            Severity.DANGER,
            positives =
                listOf(
                    "https://paypal.com@evil.tld/",
                    "https://user:pw@ex.com/",
                    "http://a@b.com",
                    "https://www.google.com@phish.example/login",
                    "https://bank.co.uk:secure@x.io/",
                    "https://login@192.168.1.1/",
                    "https://x%40y@ex.com/",
                    "https://ex.com@ex.org:8080/",
                ),
            negatives = listOf("https://ex.com/", "https://ex.com/a@b", "https://ex.com/?u=a@b", "mailto-like.com/@x"),
        )

    @Test
    fun userInfo_evidence_showsTheDeceivingPart() {
        analyzer
            .findingsFor("https://paypal.com@evil.tld/")
            .single { it.kind == FindingKind.USERINFO_DECEPTION }
            .evidence shouldBe "paypal.com@"
    }

    @Test
    fun ipLiteral_allForms_isCaution() =
        analyzer.check(
            FindingKind.IP_LITERAL_HOST,
            Severity.CAUTION,
            positives =
                listOf(
                    "http://192.168.1.1",
                    "http://[::1]/",
                    "http://0x7f.1/",
                    "http://2130706433/",
                    "http://017700000001/",
                    "http://8.8.8.8/",
                    "https://[2001:db8::1]/x",
                    "http://0x7f000001/",
                    "http://127.1/",
                ),
            negatives = listOf("http://1.example.com", "https://ex.com", "https://123.com", "https://v1.2.example.org"),
        )

    @Test
    fun ipLiteral_numericForms_decodeToTheSameAddress() {
        for (form in listOf("http://0x7f.1/", "http://2130706433/", "http://017700000001/", "http://127.1/")) {
            analyzer.findingsFor(form).single { it.kind == FindingKind.IP_LITERAL_HOST }.evidence shouldContain
                "127.0.0.1"
        }
    }

    @Test
    fun privateAddress_rangesAndLocalNames_isCaution() =
        analyzer.check(
            FindingKind.PRIVATE_ADDRESS,
            Severity.CAUTION,
            positives =
                listOf(
                    "http://10.0.0.1/",
                    "http://172.16.5.4/",
                    "http://172.31.255.255/",
                    "http://192.168.0.10/",
                    "http://127.0.0.1/",
                    "http://169.254.1.1/",
                    "http://100.64.0.1/",
                    "http://[::1]/",
                    "http://[fc00::1]/",
                    "http://[fd12:3456::1]/",
                    "http://[fe80::1]/",
                    "http://printer.local/",
                    "http://localhost:8080/",
                    "http://app.localhost/",
                    "http://0x7f.1/",
                    "http://[::ffff:192.168.1.1]/",
                    "http://0.0.0.0/",
                    "http://[::127.0.0.1]/",
                    "http://[64:ff9b::a00:1]/",
                    "http://[fec0::1]/",
                    "http://[ff02::1]/",
                    "http://198.18.0.1/",
                    "http://198.19.255.255/",
                    "http://224.0.0.1/",
                    "http://239.255.255.250/",
                    "http://255.255.255.255/",
                    "http://router.lan/",
                    "http://nas.home.arpa/",
                    "http://db.internal/",
                ),
            negatives =
                listOf(
                    "http://8.8.8.8/",
                    "http://172.32.0.1/",
                    "http://172.15.255.255/",
                    "http://100.63.255.255/",
                    "http://11.0.0.1/",
                    "http://192.169.0.1/",
                    "http://100.128.0.1/",
                    "https://local.example.com/",
                    "http://[2001:db8::1]/",
                    "https://localhost.example.com/",
                    "http://198.17.255.255/",
                    "http://198.20.0.1/",
                    "http://223.255.255.255/",
                    "http://[64:ff9c::1]/",
                    "https://lan.example.com/",
                    "https://internal.example.com/",
                ),
        )

    @Test
    fun nonStandardPort_isInfo() =
        analyzer.check(
            FindingKind.NON_STANDARD_PORT,
            Severity.INFO,
            positives =
                listOf(
                    "https://ex.com:8443",
                    "http://ex.com:8080/",
                    "https://ex.com:80/",
                    "http://ex.com:443/",
                    "https://ex.com:1/",
                    "https://ex.com:65535/",
                    "http://ex.com:3000/a",
                    "https://[::1]:9/",
                ),
            negatives = listOf("https://ex.com:443", "http://ex.com:80", "https://ex.com", "ex.com/x"),
        )

    @Test
    fun internationalNameThatImitatesLatin_isCautionWithBothForms() {
        analyzer.check(
            FindingKind.PUNYCODE_HOST,
            Severity.CAUTION,
            positives =
                listOf(
                    "https://раураl.com",
                    "https://xn--l-7sba6dbr.com",
                    "https://shop.xn--80ak6aa92e.com",
                    // "scope" in Cyrillic letters, no brand involved.
                    "https://\u0455\u0441\u043E\u0440\u0435.com",
                    // A slash that isn't one.
                    "https://ex.com\u2215login.example.net",
                ),
            negatives =
                listOf(
                    "https://ex.com",
                    "https://xn.com",
                    "https://a-xn--b.com",
                    "https://www.ex-ample.org",
                ),
        )
        val evidence =
            analyzer
                .findingsFor(
                    "https://раураl.com",
                ).single { it.kind == FindingKind.PUNYCODE_HOST }
                .evidence
        evidence shouldContain "раураl.com"
        evidence shouldContain "xn--l-7sba6dbr.com"
    }

    @Test
    fun internationalNameThatLooksLikeItself_isOnlyInfo() =
        analyzer.check(
            FindingKind.PUNYCODE_HOST,
            Severity.INFO,
            positives =
                listOf(
                    "https://пример.рф",
                    "https://bücher.de",
                    "https://日本語.jp",
                    "https://例え.テスト",
                    "https://straße.de",
                    "https://\u0995\u09BE\u0997\u099C.com",
                    "https://한국.kr",
                ),
            negatives = listOf("https://ex.com"),
        )

    @Test
    fun nameWithoutADot_isOnTheLocalNetwork() =
        analyzer.check(
            FindingKind.PRIVATE_ADDRESS,
            Severity.CAUTION,
            positives = listOf("https://intranet/", "http://router:8080/", "https://wiki./"),
            negatives = listOf("https://ex.com/", "https://8.8.8.8/", "https://[2606:4700::1111]/"),
        )

    @Test
    fun mixedScriptLabel_isDanger() =
        analyzer.check(
            FindingKind.MIXED_SCRIPT_LABEL,
            Severity.DANGER,
            positives =
                listOf(
                    "https://раypal.com",
                    "https://gοogle.com",
                    "https://аpple.com",
                    "https://micrоsoft.com",
                    "https://www.раypal.com",
                    "https://login.amazοn.de",
                    "https://ebаy.co.uk",
                    "https://neтflix.com",
                ),
            negatives =
                listOf(
                    "https://пример.рф",
                    "https://日本語.jp",
                    "https://bücher.de",
                    "https://ex.com",
                    "https://ひらがな漢字.jp",
                    "https://한국어漢字.kr",
                    "https://abc日本.jp",
                    "https://123-пример.рф",
                ),
        )

    @Test
    fun nameThatSeemsToEndSooner_isCautionWithThePretendedAddress() {
        analyzer.check(
            FindingKind.FAKE_ENDING,
            Severity.CAUTION,
            positives =
                listOf(
                    "https://usps.com-trackgst.top/us",
                    "https://myhermes.de-juds.top/de",
                    "https://www.example.com-pay.vip/",
                    "https://royalmail.co.uk-parcel.example/",
                ),
            negatives =
                listOf(
                    "https://com-track.top/",
                    "https://www.net-a-porter.com/",
                    "https://jobs.co-op.co.uk/",
                    "https://www.de-bakker.example/",
                    "https://m.uk-shop.example/",
                    "https://app.net-chef.com/",
                    "https://www.au-pair.com/",
                    "https://etri.gov-dooray.com/",
                    "https://app.eu-west-1.example.com/",
                    "https://api.us-east.example/",
                    "https://shop.example.com/",
                    "https://net-entreprises.ameli.fr/",
                ),
        )
        analyzer
            .findingsFor("https://a.usps.com-trackgst.top/us")
            .single {
                it.kind == FindingKind.FAKE_ENDING
            }.evidence shouldBe
            "usps.com"
    }

    @Test
    fun excessiveSubdomains_isInfo() =
        analyzer.check(
            FindingKind.EXCESSIVE_SUBDOMAINS,
            Severity.INFO,
            positives =
                listOf(
                    "https://a.b.c.d.e.ex.com",
                    "https://a.b.c.ex.com",
                    "https://login.secure.account.paypal.com.x.io",
                    "https://1.2.3.4.5.example.org",
                    "https://a.b.c.d.ex.co.uk",
                    "https://w.x.y.z.ex.net",
                    "https://one.two.three.four.five",
                    "https://q.w.e.r.t.y.com",
                ),
            negatives = listOf("https://www.bbc.co.uk", "https://ex.com", "https://a.b.ex.com", "http://192.168.1.1/"),
        )
}
