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
}
