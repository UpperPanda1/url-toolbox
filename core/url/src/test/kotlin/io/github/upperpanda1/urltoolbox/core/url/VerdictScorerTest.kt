package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.shouldBe
import org.junit.Test

class VerdictScorerTest {
    private fun f(
        kind: FindingKind,
        severity: Severity,
    ) = Finding(kind, severity, "x")

    @Test
    fun score_singleDanger_isDanger() {
        VerdictScorer.score(listOf(f(FindingKind.MIXED_SCRIPT_LABEL, Severity.DANGER)), isHttps = true) shouldBe
            Verdict.DANGER
    }

    @Test
    fun score_twoCautionsDifferentFamilies_isDanger() {
        val findings =
            listOf(f(FindingKind.PLAIN_HTTP, Severity.CAUTION), f(FindingKind.PUNYCODE_HOST, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = false) shouldBe Verdict.DANGER
    }

    @Test
    fun score_lookalikeAndEncodingCautions_isDanger() {
        val findings =
            listOf(
                f(FindingKind.TYPOSQUAT, Severity.CAUTION),
                f(FindingKind.ENCODED_HOST_OR_PATH_TRICKS, Severity.CAUTION),
            )
        VerdictScorer.score(findings, isHttps = true) shouldBe Verdict.DANGER
    }

    @Test
    fun score_twoCautionsSameFamily_isCaution() {
        val findings =
            listOf(f(FindingKind.IP_LITERAL_HOST, Severity.CAUTION), f(FindingKind.PRIVATE_ADDRESS, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = true) shouldBe Verdict.CAUTION
    }

    @Test
    fun score_singleCaution_isCaution() {
        VerdictScorer.score(listOf(f(FindingKind.PUNYCODE_HOST, Severity.CAUTION)), isHttps = true) shouldBe
            Verdict.CAUTION
    }

    @Test
    fun score_httpsInfoOnly_isLooksOkay() {
        val findings =
            listOf(f(FindingKind.KNOWN_SHORTENER, Severity.INFO), f(FindingKind.NON_STANDARD_PORT, Severity.INFO))
        VerdictScorer.score(findings, isHttps = true) shouldBe Verdict.LOOKS_OKAY
        VerdictScorer.score(emptyList(), isHttps = true) shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun score_httpNoFindingsOtherThanPlainHttp_isCaution() {
        VerdictScorer.score(listOf(f(FindingKind.PLAIN_HTTP, Severity.CAUTION)), isHttps = false) shouldBe
            Verdict.CAUTION
        VerdictScorer.score(emptyList(), isHttps = false) shouldBe Verdict.CAUTION
    }

    @Test
    fun score_neverSafeOffline() {
        // SAFE needs a traced redirect chain (M1b), so offline scoring never returns it.
        VerdictScorer.score(emptyList(), isHttps = true) shouldBe Verdict.LOOKS_OKAY
    }

    @Test
    fun score_tracedCleanHttps_isSafe() {
        VerdictScorer.score(
            listOf(f(FindingKind.KNOWN_SHORTENER, Severity.INFO)),
            isHttps = true,
            tracedClean = true,
        ) shouldBe
            Verdict.SAFE
    }

    @Test
    fun score_tracedCleanButNotHttps_isNotSafe() {
        VerdictScorer.score(emptyList(), isHttps = false, tracedClean = true) shouldBe Verdict.CAUTION
    }

    @Test
    fun score_tracedCleanWithCaution_isCaution() {
        VerdictScorer.score(
            listOf(f(FindingKind.PUNYCODE_HOST, Severity.CAUTION)),
            isHttps = true,
            tracedClean = true,
        ) shouldBe
            Verdict.CAUTION
    }

    @Test
    fun score_tracedCleanWithDanger_isDanger() {
        VerdictScorer.score(
            listOf(f(FindingKind.MIXED_SCRIPT_LABEL, Severity.DANGER)),
            isHttps = true,
            tracedClean = true,
        ) shouldBe
            Verdict.DANGER
    }

    @Test
    fun score_downgradeAlone_isCaution() {
        // Short links commonly send https to plain-http sites (plan review P1), so this alone is not danger.
        VerdictScorer.score(listOf(f(FindingKind.HTTPS_DOWNGRADE, Severity.CAUTION)), isHttps = false) shouldBe
            Verdict.CAUTION
    }

    @Test
    fun score_downgradeWithPlainHttp_isCautionAsOneFamily() {
        val findings =
            listOf(f(FindingKind.HTTPS_DOWNGRADE, Severity.CAUTION), f(FindingKind.PLAIN_HTTP, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = false) shouldBe Verdict.CAUTION
    }

    @Test
    fun score_downgradeWithLookalike_isDanger() {
        val findings =
            listOf(f(FindingKind.HTTPS_DOWNGRADE, Severity.CAUTION), f(FindingKind.TYPOSQUAT, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = false) shouldBe Verdict.DANGER
    }

    @Test
    fun score_tlsProblemWithPlainHttp_isCautionAsOneFamily() {
        val findings =
            listOf(f(FindingKind.TLS_PROBLEM, Severity.CAUTION), f(FindingKind.PLAIN_HTTP, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = false) shouldBe Verdict.CAUTION
    }

    @Test
    fun score_plainHttpOnAPrivateAddress_isOneCaution() {
        val home =
            listOf(
                f(FindingKind.PLAIN_HTTP, Severity.CAUTION),
                f(FindingKind.IP_LITERAL_HOST, Severity.CAUTION),
                f(FindingKind.PRIVATE_ADDRESS, Severity.CAUTION),
            )
        VerdictScorer.score(home, isHttps = false) shouldBe Verdict.CAUTION
        // A lookalike on the home network is still two different warnings.
        VerdictScorer.score(home + f(FindingKind.TYPOSQUAT, Severity.CAUTION), isHttps = false) shouldBe Verdict.DANGER
    }

    @Test
    fun score_plainHttpOnAPublicIp_isStillDanger() {
        val findings =
            listOf(f(FindingKind.PLAIN_HTTP, Severity.CAUTION), f(FindingKind.IP_LITERAL_HOST, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = false) shouldBe Verdict.DANGER
    }

    @Test
    fun score_hiddenDestination_isUnknownEvenAfterACleanTrace() {
        val info = listOf(f(FindingKind.KNOWN_SHORTENER, Severity.INFO))
        VerdictScorer.score(info, isHttps = true, destinationHidden = true) shouldBe Verdict.UNKNOWN
        VerdictScorer.score(info, isHttps = true, tracedClean = true, destinationHidden = true) shouldBe Verdict.UNKNOWN
    }

    @Test
    fun score_hiddenDestinationWithAWarning_keepsTheWarning() {
        val http = listOf(f(FindingKind.PLAIN_HTTP, Severity.CAUTION))
        VerdictScorer.score(http, isHttps = false, destinationHidden = true) shouldBe Verdict.CAUTION
        val danger = listOf(f(FindingKind.TYPOSQUAT, Severity.DANGER))
        VerdictScorer.score(danger, isHttps = true, destinationHidden = true) shouldBe Verdict.DANGER
    }

    @Test
    fun score_brandNameAndPlainHttp_isDanger() {
        val findings = listOf(f(FindingKind.BRAND_NAME, Severity.CAUTION), f(FindingKind.PLAIN_HTTP, Severity.CAUTION))
        VerdictScorer.score(findings, isHttps = false) shouldBe Verdict.DANGER
        // Two lookalike warnings are one family.
        val twice = listOf(f(FindingKind.BRAND_NAME, Severity.CAUTION), f(FindingKind.TYPOSQUAT, Severity.CAUTION))
        VerdictScorer.score(twice, isHttps = true) shouldBe Verdict.CAUTION
    }
}
