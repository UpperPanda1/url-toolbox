package io.github.upperpanda1.urltoolbox.core.ui

import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class FindingCopyTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun FindingCopy.read() =
        context.getString(title, *titleArgs.toTypedArray()) to context.getString(text, *textArgs.toTypedArray())

    private fun finding(
        kind: FindingKind,
        evidence: String,
        brand: String? = null,
    ) = Finding(kind, Severity.CAUTION, evidence, brand, brand?.let { "$it.com" })

    @Test
    fun copy_everyKind_hasATitleAndASentenceWithNoEmptyPlaceholder() {
        FindingKind.entries.forEach { kind ->
            val (title, text) = finding(kind, "x (y)", brand = "PayPal").copy("example.com", "example.com").read()
            title.isNotBlank() shouldBe true
            text.isNotBlank() shouldBe true
            (title + text) shouldNotContain "%"
        }
    }

    @Test
    fun copy_lookalike_namesTheBrandByItsAddress() {
        finding(FindingKind.CONFUSABLE_LOOKALIKE, "paypa1", brand = "paypal").copy(null, null).read() shouldBe
            ("Looks like paypal.com" to "Some letters are look-alikes; this is not paypal.com.")
    }

    @Test
    fun copy_noBrandAddress_fallsBackToTheBrandName() {
        Finding(
            FindingKind.TYPOSQUAT,
            Severity.CAUTION,
            "paypai",
            relatedBrand = "paypal",
        ).copy(null, null).read().first shouldBe
            "Close to paypal"
    }

    @Test
    fun copy_brandInSubdomain_namesTheRealSite() {
        finding(FindingKind.BRAND_IN_SUBDOMAIN, "paypal", brand = "paypal")
            .copy("paypal.example.net", "example.net")
            .read()
            .second shouldBe "The site is really example.net."
    }

    @Test
    fun copy_port_punycodeAndLength_takeTheirNumbersFromTheEvidence() {
        finding(FindingKind.NON_STANDARD_PORT, ":8443").copy(null, null).read().second shouldBe
            "8443 isn't the usual door for websites."
        finding(FindingKind.PUNYCODE_HOST, "аpple.com (xn--pple-43d.com)").copy(null, null).read().second shouldBe
            "Shown as аpple.com; written as xn--pple-43d.com. Check the letters carefully."
        finding(FindingKind.VERY_LONG_URL, "312 characters").copy(null, null).read().second shouldBe
            "312 characters; long links can hide where they go."
    }

    @Test
    fun copy_brandName_doesNotClaimAMisspelling() {
        finding(FindingKind.BRAND_NAME, "paypal-login", brand = "paypal").copy(null, null).read() shouldBe
            ("Uses the name of paypal.com" to "It isn't one of the addresses we know for paypal.com.")
    }

    @Test
    fun copy_internationalNameThatLooksHonest_doesNotWarn() {
        Finding(FindingKind.PUNYCODE_HOST, Severity.INFO, "münchen.de (xn--mnchen-3ya.de)")
            .copy(null, null)
            .read()
            .second shouldBe "Shown as münchen.de; written as xn--mnchen-3ya.de."
    }

    @Test
    fun copy_fakeEnding_namesBothAddresses() {
        finding(FindingKind.FAKE_ENDING, "usps.com").copy("usps.com-track.top", "com-track.top").read() shouldBe
            ("Looks like usps.com, but isn't" to "The name goes on after that; the site is really com-track.top.")
    }

    @Test
    fun copy_userInfo_namesTheRealHost() {
        finding(FindingKind.USERINFO_DECEPTION, "paypal.com@").copy("evil.example", "example").read().second shouldBe
            "Everything before the @ is ignored; the site is really evil.example."
    }

    @Test
    fun copy_englishEvidence_isNotShown() {
        finding(FindingKind.EXCESSIVE_SUBDOMAINS, "12 parts").copy(null, null).evidence.shouldBeNull()
        finding(FindingKind.CHECK_INCOMPLETE, "the check stopped early").copy(null, null).evidence.shouldBeNull()
        finding(FindingKind.TLS_PROBLEM, "bad.example").copy(null, null).evidence shouldBe "bad.example"
    }

    @Test
    fun copy_scanners_sayHowMany_andThatFewCanBeWrong() {
        fun read(
            severity: Severity,
            evidence: String,
        ) = Finding(FindingKind.SCANNERS_FLAG_IT, severity, evidence).copy(null, null).read()

        read(Severity.DANGER, "7/80") shouldBe
            ("Scanners flag this link" to "7 of 80 scanners on VirusTotal flag it.")
        read(Severity.CAUTION, "1/80") shouldBe
            (
                "One scanner flags this link" to
                    "1 of 80 scanners on VirusTotal flags it. A single one is sometimes wrong."
            )
        val found = Finding(FindingKind.SCANNERS_FLAG_IT, Severity.DANGER, "7/80").copy("bit.ly", null).read()
        found shouldBe
            ("Scanners flag the link you checked" to "7 of 80 scanners on VirusTotal flag the one on bit.ly.")
        Finding(FindingKind.SCANNERS_FLAG_IT, Severity.CAUTION, "1/80").copy("bit.ly", null).read() shouldBe
            ("One scanner flags the link you checked" to "1 of 80 scanners on VirusTotal flags the one on bit.ly.")
        read(Severity.CAUTION, "3/80") shouldBe
            (
                "Some scanners doubt this link" to
                    "3 of 80 scanners on VirusTotal flag it, but no more than one calls it harmful."
            )
    }
}
