package io.github.upperpanda1.urltoolbox.core.url.lookalike

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.UrlParser
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import okhttp3.HttpUrl.Companion.toHttpUrl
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
    fun hyphenatedBrand_isTheBrandsNameElsewhere() {
        only("https://paypal-login.com").let {
            it.kind shouldBe FindingKind.BRAND_NAME
            it.severity shouldBe Severity.CAUTION
            it.relatedBrand shouldBe "paypal"
        }
        only("https://secure-netflix.net").relatedBrand shouldBe "netflix"
    }

    @Test
    fun sameNameOnAnotherDomain_isTheBrandsNameElsewhere() {
        only("https://paypal.xyz").let {
            it.kind shouldBe FindingKind.BRAND_NAME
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
    fun shortBrands_onlyWithAPhishingOrDeliveryWord() {
        findings("https://hq.com").shouldBeEmpty()
        findings("https://ups-and-downs.example").shouldBeEmpty()
        findings("https://dhl.example.com").shouldBeEmpty()
        only("https://dhl-parcel.com").relatedBrand shouldBe "dhl"
        only("https://ups-tracking.com").relatedBrand shouldBe "ups"
        only("https://dhl.com.track-id.top").kind shouldBe FindingKind.BRAND_IN_SUBDOMAIN
    }

    private fun assertBrandName(vararg urls: String) =
        urls.forEach { url ->
            withClue(url) {
                val finding = only(url)
                finding.kind shouldBe FindingKind.BRAND_NAME
                finding.severity shouldBe Severity.CAUTION
            }
        }

    @Test
    fun brandJoinedToALoginWord_isTheBrandsNameElsewhere() =
        assertBrandName(
            "https://paypallogin.com",
            "https://loginpaypal.com",
            "https://amazonsupport.com",
            "https://netflixbilling.com",
            "https://applesupport.com",
            "https://ebaysupport.com",
            "https://amazonhelpdesks.com",
            "https://amazonsecurity001.shop",
            "https://amazononlineaccountprotection.duckdns.org",
            "https://mypaypal.com",
            "https://wwwpaypal.com",
            "https://paypal123.com",
        )

    @Test
    fun brandJoinedToAnOrdinaryWord_noFinding() {
        for (url in listOf(
            "https://appleinsider.com",
            "https://9to5google.com",
            "https://nintendolife.com",
            "https://steamdb.info",
            "https://amazonmusic.com",
            "https://metalsucks.net",
            "https://targetoptical.com",
            "https://visaservice.example",
            "https://supportbee.com",
            "https://snapple.com",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
    }

    @Test
    fun lookalikeAsPartOfAName_isDanger() {
        for (url in listOf("https://paypa1-login.com", "https://secure-g00gle.net", "https://paypall-login.com")) {
            withClue(url) { only(url).severity shouldBe Severity.DANGER }
        }
    }

    @Test
    fun accentedBrand_isConfusable() {
        for (url in listOf(
            "https://ébay.com",
            "https://citibànk.com",
            "https://xn--gogle-jye.cf",
            "https://faceßook.com",
        )) {
            withClue(url) { only(url).severity shouldBe Severity.DANGER }
        }
        only("https://ébay.com").kind shouldBe FindingKind.CONFUSABLE_LOOKALIKE
    }

    @Test
    fun trickedBrandInSubdomain_isFound() {
        for ((url, severity) in listOf(
            "https://paypa1.example.net" to Severity.DANGER,
            "https://раypal.example.net" to Severity.DANGER,
            "https://account.xn--amazn-mua.example.net" to Severity.DANGER,
            "https://paypal-login.example.net" to Severity.CAUTION,
            "https://secure-paypal.example.net" to Severity.CAUTION,
            "https://anazon.example.net" to Severity.CAUTION,
            "https://paypal-com.example.net" to Severity.DANGER,
            "https://www-paypal-com.example.net" to Severity.DANGER,
        )) {
            withClue(url) {
                val finding = only(url)
                finding.kind shouldBe FindingKind.BRAND_IN_SUBDOMAIN
                finding.severity shouldBe severity
            }
        }
    }

    /** Short addresses (ups.com, t.co, me.com) are the beginning of many ordinary names. */
    @Test
    fun brandAddressThatOnlyBeginsAnotherName_isNotSpelledOut() {
        for (url in listOf(
            "https://start-ups-community.example.com/",
            "https://my-x-company.example.com/",
            "https://about-me-comics.example.com/",
            "https://the-apple-community.example.com/",
            "https://a.ups.community.example.com/",
            "https://start-ups.com.example.net/",
            // The shortest addresses (x.com, g.co, t.co, me.com, pin.it) with hyphens are ordinary words, too.
            "https://x-com-files.example.com/",
            "https://plan-g-co.example.com/",
            "https://at-t-co-op.example.com/",
            "https://let-me-com.example.com/",
            "https://pin-it-now.example.com/",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
        // Whole, at the end or in the middle, it still is.
        for (url in listOf(
            "https://www.ups.com.example.net/",
            "https://my-ups-com.example.net/",
            "https://track-ups-com-id.example.net/",
            "https://www.apple.com-id.example.net/",
            // Addresses with a hyphen of their own.
            "https://t-mobile.com.example.net/",
            "https://www-t-mobile-com.example.net/",
            // A short one counts when it is dressed up as an address, or with dots.
            "https://www-x-com.example.net/",
            "https://x-com-login.example.net/",
            "https://x.com.example.net/",
        )) {
            withClue(url) { only(url).severity shouldBe Severity.DANGER }
        }
    }

    @Test
    fun softwarePeopleHostThemselves_noFindingAsASubdomain() {
        for (url in listOf(
            "https://gitlab.gnome.org/x",
            "https://gitlab.freedesktop.org",
            "https://github.example.com",
            "https://outlook.example.com/owa",
            "https://wordpress.example.com",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
        // Its own address spelled out in front of another one is still a trick.
        only("https://github.com.example.net").severity shouldBe Severity.DANGER
        only("https://gitlab.xyz").kind shouldBe FindingKind.BRAND_NAME
    }

    @Test
    fun brandsOwnCountryAndSideDomains_noFindings() {
        for (url in listOf(
            "https://www.google.co.ke/",
            "https://google.com.bd",
            "https://ebay.at",
            "https://github.blog",
            "https://facebook.github.io/react",
            "https://spotify.link/abc",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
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

    @Test
    fun honestWordsNearABrand_noFindings() {
        for (url in listOf(
            "https://www.mobile.de",
            "https://cloud.example.com",
            "https://ibas.finance.gov.bd",
            "https://word.cloud.microsoft",
            "https://www.lexpress.fr",
            "https://www.telegraf.rs",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
    }

    /**
     * The analyser trusts everything on an official domain, so an entry must be a domain of its own (or a
     * shared suffix such as github.io, which is no one's domain and so is never matched). `amazon.com.be` once
     * stood here and made all of `com.be` official.
     */
    @Test
    fun bundledDomains_areNeverPartOfSomeoneElses() {
        BrandIndex
            .bundled()
            .officialDomains
            .filterNot { "https://$it/".toHttpUrl().topPrivateDomain().let { own -> own == null || own == it } }
            .shouldBeEmpty()
    }

    @Test
    fun officialAddressUnderASharedDomain_isTrustedAloneNotItsNeighbours() {
        findings("https://www.amazon.com.be/").shouldBeEmpty()
        findings("https://weixin.qq.com/r/x").shouldBeEmpty()
        only("https://paypal.com.be/").severity shouldBe Severity.DANGER
    }

    @Test
    fun brandWithAHyphenInside_isTheBrandsName() {
        for ((url, brand) in listOf(
            "https://wells-fargo-login.top" to "wellsfargo",
            "https://alerts-for-lloyds-bank.com" to "lloydsbank",
            "https://am-az-on-support.com" to "amazon",
            "https://air-bnb-rooms.com" to "airbnb",
            "https://drop-box-login.com" to "dropbox",
        )) {
            withClue(url) {
                val finding = only(url)
                finding.kind shouldBe FindingKind.BRAND_NAME
                finding.severity shouldBe Severity.CAUTION
                finding.relatedBrand shouldBe brand
            }
        }
        val before = only("https://action-required-pay-pal.example.com")
        before.kind shouldBe FindingKind.BRAND_IN_SUBDOMAIN
        before.severity shouldBe Severity.CAUTION
    }

    /** Names that are words, or short, come together by chance: `tar-get-ready`, `e-bay-window`. */
    @Test
    fun wordsAndShortNamesWithAHyphenInside_areLeftAlone() {
        for (url in listOf(
            "https://tar-get-ready.com",
            "https://e-bay-window-shop.com",
            "https://boo-king-size-beds.com",
            "https://git-lab-notes.example.com",
            "https://my-pay-palace.com",
            "https://ballot-drop-box.org",
            "https://robin-hood-festival.com",
            "https://best-buy-tyres.com",
            "https://us-bank-holidays.com",
            "https://www.t-mobile.pl/",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
    }

    /** Each was warned about when the web's 50,000 most visited sites went through the engine (2026-12-28). */
    @Test
    fun honestSitesOfTheMostVisited_areLeftAlone() {
        for (url in listOf(
            "https://delivery.example.com",
            "https://hm.delivery-status.com",
            "https://openapi.example.net",
            "https://transfer.example.jp",
            "https://etransfer.interac.ca",
            "https://www.isbank.com.tr",
            "https://www.tbank.ru",
            "https://banking.commercebank.com",
            "https://my.ymobile.jp",
            "https://www.yorkpress.co.uk",
            "https://www.pcgames.de",
            "https://patient.klara.com",
            "https://postal.ninja",
            "https://www.zalando-lounge.de",
            "https://www.paypay-bank.co.jp",
            "https://www.santander.pt",
            "https://support.reddithelp.com",
            "https://mailchi.mp/abc",
            "https://outlook.office.com.mcas.ms",
            "https://www.hsbc.bank.in",
        )) {
            withClue(url) { findings(url).shouldBeEmpty() }
        }
        only("https://deliverro.com").relatedBrand shouldBe "deliveroo"
        only("https://hsbc.login.bank.in").severity shouldBe Severity.DANGER
    }
}
