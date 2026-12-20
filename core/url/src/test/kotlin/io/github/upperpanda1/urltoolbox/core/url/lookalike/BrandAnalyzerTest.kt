package io.github.upperpanda1.urltoolbox.core.url.lookalike

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.UrlParser
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class BrandAnalyzerTest {
    private val analyzer = BrandAnalyzer(BrandIndex.bundled())

    private fun findings(url: String): List<Finding> = analyzer.analyze((UrlParser.parse(url) as ParseResult.Http).url)

    private fun only(url: String): Finding = findings(url).single()

    @Test
    fun officialDomain_noFindings() {
        for (url in listOf(
            "https://amazon.de",
            "https://www.amazon.co.uk/x",
            "https://paypal.me/a",
            "https://store.steampowered.com",
            "https://paypay.ne.jp",
            "https://accounts.google.com",
            "https://github.io",
            "https://login.microsoftonline.com",
            // Telegraph, Telegram's own publishing site (telegram.org/blog/telegraph); was a typosquat.
            "https://telegra.ph/some-post-08-16",
        )) {
            findings(url).shouldBeEmpty()
        }
    }

    @Test
    fun cyrillicPaypal_confusable() {
        val finding = only("https://раураl.com")
        finding.kind shouldBe FindingKind.CONFUSABLE_LOOKALIKE
        finding.severity shouldBe Severity.DANGER
        finding.relatedBrand shouldBe "paypal"
        finding.relatedDomain shouldBe "paypal.com"
    }

    @Test
    fun mainDomain_prefersTheBrandsDotCom_elseItsFirstDomain() {
        val index =
            BrandIndex(
                listOf(
                    Brand("acme", linkedSetOf("acme.ne.jp", "acme.com")),
                    Brand("zeta", linkedSetOf("zeta.co.jp", "zeta.de")),
                ),
            )

        index.entries.map { it.mainDomain } shouldBe listOf("acme.com", "zeta.co.jp")
    }

    @Test
    fun digitAndRnLookalikes_confusable() {
        // Unicode maps 1 -> l, 0 -> O and m -> rn (see ConfusablesTest).
        only("https://paypa1.com").let {
            it.kind shouldBe FindingKind.CONFUSABLE_LOOKALIKE
            it.relatedBrand shouldBe
                "paypal"
        }
        only("https://g00gle.com").relatedBrand shouldBe "google"
        only("https://rnicrosoft.com").let {
            it.kind shouldBe FindingKind.CONFUSABLE_LOOKALIKE
            it.relatedBrand shouldBe
                "microsoft"
        }
        only("https://instagrarn.com").relatedBrand shouldBe "instagram"
    }

    @Test
    fun oneEditFromLongBrand_typosquatDanger() {
        for ((url, brand) in listOf(
            "https://paypall.com" to "paypal",
            "https://netflx.com" to "netflix",
            "https://amazom.com" to "amazon",
            "https://bnakofamerica.com" to "bankofamerica",
            "https://bankofamerca.com" to "bankofamerica",
            "https://coinbsae.com" to "coinbase",
            "https://whatsap.com" to "whatsapp",
        )) {
            val finding = only(url)
            finding.kind shouldBe FindingKind.TYPOSQUAT
            finding.severity shouldBe Severity.DANGER
            finding.relatedBrand shouldBe brand
        }
    }

    @Test
    fun doubleVForW_typosquatDanger() {
        // vv -> w is mapped before measuring; Unicode's table has no two-letter lookalikes.
        only("https://vvhatsapp.com").let {
            it.kind shouldBe FindingKind.TYPOSQUAT
            it.relatedBrand shouldBe "whatsapp"
        }
    }

    @Test
    fun twoEditsFromShortBrand_noFinding() {
        // Brands of six to eight letters allow one edit, so two edits away is not reported.
        findings("https://netfxax.com").shouldBeEmpty()
    }

    @Test
    fun twoEditsFromLongerBrand_typosquatDanger() {
        only("https://bankofamrca.com").kind shouldBe FindingKind.TYPOSQUAT
    }

    @Test
    fun hyphenatedBrand_typosquatCaution() {
        only("https://paypal-login.com").let {
            it.kind shouldBe FindingKind.TYPOSQUAT
            it.severity shouldBe Severity.CAUTION
            it.relatedBrand shouldBe "paypal"
        }
        only("https://secure-netflix.net").relatedBrand shouldBe "netflix"
    }

    @Test
    fun sameNameOnAnotherDomain_typosquatCaution() {
        only("https://paypal.xyz").let {
            it.kind shouldBe FindingKind.TYPOSQUAT
            it.severity shouldBe Severity.CAUTION
        }
    }

    @Test
    fun brandInSubdomain_danger() {
        only("https://paypal.com.account-verify.xyz").let {
            it.kind shouldBe FindingKind.BRAND_IN_SUBDOMAIN
            it.severity shouldBe Severity.DANGER
            it.relatedBrand shouldBe "paypal"
        }
        only("https://netflix.billing-update.info").kind shouldBe FindingKind.BRAND_IN_SUBDOMAIN
    }

    @Test
    fun wordBrands_onlyFlaggedWithPhishingSignals() {
        // Brands that are ordinary words (apple, booking, target) only count with a login-style word
        // or their own domain in the subdomain, so ordinary sites stay quiet.
        findings("https://apple-pie-recipes.com").shouldBeEmpty()
        findings("https://apple.example.com").shouldBeEmpty()
        findings("https://booking-system.org").shouldBeEmpty()
        only("https://apple-support.com").relatedBrand shouldBe "apple"
        only("https://apple.com.id-verify.top").kind shouldBe FindingKind.BRAND_IN_SUBDOMAIN
        only("https://аpple.com").kind shouldBe FindingKind.CONFUSABLE_LOOKALIKE
    }

    @Test
    fun unrelatedAndNearbyWords_noFindings() {
        for (url in listOf(
            "https://example.com",
            "https://bankofexample.org",
            "https://apply.com",
            "https://easy.com",
            "https://temp.com",
            "https://cooking.com",
            "https://googlefonts.example.com.au",
            "https://wikipedia.org",
            "https://my-ebook.example",
            "https://my.paypalpartner.example",
        )) {
            findings(url).shouldBeEmpty()
        }
    }

    @Test
    fun shortBrandExcluded() {
        findings("https://hq.com").shouldBeEmpty()
        findings("https://ups-tracking.com").shouldBeEmpty()
        // dhl is not a word brand, so only its three-letter length keeps it out (a known gap).
        findings("https://dhl-parcel.com").shouldBeEmpty()
    }

    @Test
    fun uppercaseTrailingDot_sameAsLowercase() {
        findings("https://PAYPA1.COM.") shouldBe findings("https://paypa1.com")
    }

    @Test
    fun ipHost_noFindings() {
        findings("http://192.168.1.1/paypal").shouldBeEmpty()
    }

    @Test
    fun bundledIndex_hasAtLeast150Brands() {
        BrandIndex.bundled().size shouldBeGreaterThanOrEqual 150
    }
}
