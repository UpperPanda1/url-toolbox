package io.github.upperpanda1.urltoolbox.core.url.lookalike

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.analyze.Analyzer
import io.github.upperpanda1.urltoolbox.core.url.text.toUnicodeLabel

/**
 * Lookalikes of known brands (url-safety-engine.md §3), checked against the registrable domain's
 * label (`paypa1` in `paypa1.com`) and the labels to its left. Rules, first match per brand wins:
 * 1. an official domain of any brand is never a lookalike;
 * 2. same skeleton as the brand name but different text: CONFUSABLE_LOOKALIKE, DANGER;
 * 3. within one edit of a 6–8 letter brand name, or two edits of a longer one, after mapping
 *    rn→m, vv→w, 0→o, 1→l: TYPOSQUAT, DANGER (not for word brands);
 * 4. the brand name as one hyphen-separated part (`paypal-login`), or the exact name on another
 *    domain (`paypal.xyz`): TYPOSQUAT, CAUTION;
 * 5. the brand name as a subdomain of someone else's domain: BRAND_IN_SUBDOMAIN, DANGER.
 * Brand names shorter than four letters are skipped. Word brands need a login-style word next to
 * the name (rule 4) or one of their own domains spelled out in the subdomain (rule 5).
 * Only the closest match is reported (`paypa1` imitates paypal, not paypay): the strongest kind
 * first, then the fewest edits.
 */
class BrandAnalyzer(
    private val index: BrandIndex,
) : Analyzer {
    override fun analyze(url: ParsedHttpUrl): List<Finding> {
        val registrable = url.registrableDomain ?: return emptyList()
        if (registrable in index.officialDomains) return emptyList()
        val asciiLabel = registrable.substringBefore('.')
        val label = toUnicodeLabel(asciiLabel)
        val labelSkeleton = Confusables.skeleton(label)
        val subdomain =
            url.asciiHost
                .removeSuffix(registrable)
                .trimEnd('.')
                .split('.')
                .filter { it.isNotEmpty() }
        return index.entries
            .filter { it.brand.brand.length >= MIN_BRAND_LENGTH }
            .mapNotNull { entry -> match(entry, label, labelSkeleton, subdomain) }
            .minByOrNull { it.rank }
            ?.let { listOf(it.finding) }
            .orEmpty()
    }

    /** A candidate finding; lower [rank] is a closer match. */
    private class Match(
        val rank: Int,
        val finding: Finding,
    )

    private fun match(
        entry: BrandIndex.Entry,
        label: String,
        labelSkeleton: String,
        subdomain: List<String>,
    ): Match? {
        val name = entry.brand.brand
        val word = entry.brand.word
        val edits = if (word) null else typoEdits(label, name)
        return when {
            label != name && labelSkeleton == entry.skeleton ->
                Match(RANK_CONFUSABLE, finding(FindingKind.CONFUSABLE_LOOKALIKE, Severity.DANGER, label, entry))
            !word && label == name ->
                Match(
                    RANK_SAME_NAME,
                    finding(FindingKind.TYPOSQUAT, Severity.CAUTION, label, entry),
                )
            edits != null -> Match(RANK_TYPO + edits, finding(FindingKind.TYPOSQUAT, Severity.DANGER, label, entry))
            inSubdomain(entry, subdomain) ->
                Match(
                    RANK_SUBDOMAIN,
                    finding(FindingKind.BRAND_IN_SUBDOMAIN, Severity.DANGER, subdomain.joinToString("."), entry),
                )
            hyphenUse(
                label,
                name,
                word,
            ) -> Match(RANK_HYPHEN, finding(FindingKind.TYPOSQUAT, Severity.CAUTION, label, entry))
            else -> null
        }
    }

    /** Edits between [label] and a brand name long enough for typo checks, or null when too far. */
    private fun typoEdits(
        label: String,
        name: String,
    ): Int? {
        if (name.length < MIN_TYPO_LENGTH || label == name) return null
        val maxEdits = if (name.length <= SHORT_BRAND_LENGTH) 1 else 2
        val mapped = TYPO_MAP.entries.fold(label) { text, (from, to) -> text.replace(from, to) }
        return damerauLevenshtein(mapped, name, maxEdits).takeIf { it <= maxEdits }
    }

    private fun hyphenUse(
        label: String,
        name: String,
        word: Boolean,
    ): Boolean {
        val parts = label.split('-')
        if (parts.size < 2 || name !in parts) return false
        return !word || parts.any { it in PHISHING_WORDS }
    }

    /**
     * The brand name as a subdomain label. Word brands count only when one of their own domains is
     * spelled out in the subdomain (`apple.com.evil.top`).
     */
    private fun inSubdomain(
        entry: BrandIndex.Entry,
        subdomain: List<String>,
    ): Boolean {
        val joined = subdomain.joinToString(".")
        val spelledOut =
            entry.officialDomains.any { domain ->
                joined == domain || joined.startsWith("$domain.") || joined.contains(".$domain")
            }
        return entry.brand.brand in subdomain && (!entry.brand.word || spelledOut)
    }

    private fun finding(
        kind: FindingKind,
        severity: Severity,
        evidence: String,
        entry: BrandIndex.Entry,
    ) = Finding(kind, severity, evidence, relatedBrand = entry.brand.brand, relatedDomain = entry.mainDomain)

    private companion object {
        const val RANK_CONFUSABLE = 0
        const val RANK_SAME_NAME = 1
        const val RANK_TYPO = 2 // plus the number of edits (0 to 2)
        const val RANK_SUBDOMAIN = 5
        const val RANK_HYPHEN = 6
        const val MIN_BRAND_LENGTH = 4
        const val MIN_TYPO_LENGTH = 6
        const val SHORT_BRAND_LENGTH = 8
        val TYPO_MAP = linkedMapOf("rn" to "m", "vv" to "w", "0" to "o", "1" to "l")
        val PHISHING_WORDS =
            setOf(
                "login",
                "signin",
                "logon",
                "verify",
                "verification",
                "secure",
                "security",
                "account",
                "accounts",
                "support",
                "help",
                "service",
                "update",
                "billing",
                "payment",
                "wallet",
                "auth",
                "id",
                "unlock",
                "confirm",
            )
    }
}
