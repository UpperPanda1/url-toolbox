package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/** Turns findings into one verdict (url-safety-engine.md §6). Only a clean trace gives SAFE. */
object VerdictScorer {
    private enum class Family { TRANSPORT, HOST, LOOKALIKE, ENCODING, OTHER }

    private val families: Map<FindingKind, Family> =
        mapOf(
            FindingKind.PLAIN_HTTP to Family.TRANSPORT,
            FindingKind.HTTPS_DOWNGRADE to Family.TRANSPORT,
            FindingKind.TLS_PROBLEM to Family.TRANSPORT,
            FindingKind.IP_LITERAL_HOST to Family.HOST,
            FindingKind.PRIVATE_ADDRESS to Family.HOST,
            FindingKind.PUNYCODE_HOST to Family.HOST,
            FindingKind.MIXED_SCRIPT_LABEL to Family.HOST,
            FindingKind.CONFUSABLE_LOOKALIKE to Family.LOOKALIKE,
            FindingKind.TYPOSQUAT to Family.LOOKALIKE,
            FindingKind.BRAND_IN_SUBDOMAIN to Family.LOOKALIKE,
            FindingKind.BRAND_NAME to Family.LOOKALIKE,
            FindingKind.FAKE_ENDING to Family.LOOKALIKE,
            FindingKind.ENCODED_HOST_OR_PATH_TRICKS to Family.ENCODING,
            FindingKind.INVISIBLE_OR_BIDI_CHARS to Family.ENCODING,
        )

    /**
     * DANGER for any danger finding, or for caution findings from two different families (they
     * reinforce each other, such as plain HTTP on a punycode host); CAUTION for any other caution;
     * for https with nothing worse than information, UNKNOWN when the link hides where it goes
     * ([destinationHidden]), SAFE when the redirect chain was traced clean ([tracedClean]) and LOOKS_OKAY
     * otherwise; CAUTION otherwise.
     *
     * Plain HTTP on a private address is normal (routers, printers), so there it adds nothing to the
     * private-address caution instead of making the two together a danger.
     */
    fun score(
        findings: List<Finding>,
        isHttps: Boolean,
        tracedClean: Boolean = false,
        destinationHidden: Boolean = false,
    ): Verdict {
        val onPrivateAddress = findings.any { it.kind == FindingKind.PRIVATE_ADDRESS }
        val cautionFamilies =
            findings
                .filter { it.severity == Severity.CAUTION }
                .filterNot { onPrivateAddress && it.kind == FindingKind.PLAIN_HTTP }
                .map { families[it.kind] ?: Family.OTHER }
                .toSet()
        return when {
            findings.any { it.severity == Severity.DANGER } || cautionFamilies.size >= 2 -> Verdict.DANGER
            cautionFamilies.isNotEmpty() || !isHttps -> Verdict.CAUTION
            destinationHidden -> Verdict.UNKNOWN
            tracedClean -> Verdict.SAFE
            else -> Verdict.LOOKS_OKAY
        }
    }
}
