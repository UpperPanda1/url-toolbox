package io.github.upperpanda1.urltoolbox.core.url.lookalike

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.analyze.Analyzer
import io.github.upperpanda1.urltoolbox.core.url.text.toUnicodeLabel

/**
 * Lookalikes of known brands (url-safety-engine.md §3), checked against the registrable domain's name
 * (`paypa1` in `paypa1.com`) and the names to its left. An official domain of any brand is never flagged.
 * In the domain's own name, or a hyphen-separated part of it:
 * 1. the brand in look-alike letters or with accents added: CONFUSABLE_LOOKALIKE, DANGER;
 * 2. one edit from a 6 to 8 letter brand, or two from a longer one, after mapping rn→m, vv→w, 0→o, 1→l:
 *    TYPOSQUAT, DANGER (a hyphenated part only next to a phishing word; not for word brands);
 * 3. the brand spelled right on another ending (`paypal.xyz`), as a hyphenated part (`paypal-shop`), with
 *    hyphens inside (`pay-pal-shop`), or joined to phishing words or digits (`paypallogin`, `paypal123`):
 *    BRAND_NAME, CAUTION.
 * In a subdomain of someone else's domain: BRAND_IN_SUBDOMAIN, DANGER for the brand itself or in look-alike
 * letters, CAUTION for a misspelling or the brand with a phishing word.
 *
 * Ordinary words that are brands (apple, target), software people host themselves (gitlab) and names under
 * four letters (dhl) need more: see [Brand.word], [Brand.selfHosted] and [PhishingWords]. Only the closest match
 * is reported (`paypa1` imitates paypal, not paypay).
 */
class BrandAnalyzer(
    private val index: BrandIndex,
) : Analyzer {
    override fun analyze(url: ParsedHttpUrl): List<Finding> {
        val registrable = url.registrableDomain ?: return emptyList()
        if (index.isOfficial(url.asciiHost, registrable)) return emptyList()
        val asciiName = registrable.substringBefore('.')
        val name = Label(toUnicodeLabel(asciiName))
        val site = Site(name, suffix = registrable.substringAfter('.', ""))
        val subdomain = url.asciiHost.removeSuffix(registrable).trimEnd('.')
        val sub =
            Subdomain(subdomain, subdomain.split('.').filter { it.isNotEmpty() }.map { Label(toUnicodeLabel(it)) })
        return index.entries
            .mapNotNull { entry -> matchName(entry, site) ?: matchSubdomain(entry, sub) }
            .minByOrNull { it.rank }
            ?.let { listOf(it.finding) }
            .orEmpty()
    }

    private class Site(
        val name: Label,
        val suffix: String,
    )

    private class Subdomain(
        val text: String,
        val labels: List<Label>,
    )

    /** A candidate finding; lower [rank] is a closer match. */
    private class Match(
        val rank: Int,
        val finding: Finding,
    )

    private fun matchName(
        entry: BrandIndex.Entry,
        site: Site,
    ): Match? {
        val label = site.name
        val brand = entry.brand

        fun match(
            rank: Int,
            kind: FindingKind,
            severity: Severity,
        ) = Match(rank, finding(kind, severity, label.text, entry))
        val edits = if (brand.word) null else label.whole.typoEdits(brand)
        val short = brand.brand.length < MIN_BRAND_LENGTH
        return when {
            short -> if (hyphenUse(label, entry)) match(RANK_NAME, FindingKind.BRAND_NAME, Severity.CAUTION) else null
            (label.parts + label.whole).any { it.looksLike(entry) } ->
                match(RANK_CONFUSABLE, FindingKind.CONFUSABLE_LOOKALIKE, Severity.DANGER)
            label.text == brand.brand ->
                if (sameNameElsewhere(
                        brand,
                        site,
                    )
                ) {
                    match(RANK_SAME, FindingKind.BRAND_NAME, Severity.CAUTION)
                } else {
                    null
                }
            edits != null -> match(RANK_TYPO + edits, FindingKind.TYPOSQUAT, Severity.DANGER)
            misspelledPart(label, brand) -> match(RANK_TYPO_PART, FindingKind.TYPOSQUAT, Severity.DANGER)
            hyphenUse(label, entry) || label.hidesInHyphens(brand) || PhishingWords.joinedTo(brand, label.text) ->
                match(RANK_NAME, FindingKind.BRAND_NAME, Severity.CAUTION)
            else -> null
        }
    }

    /** The exact name on another ending. Self-hosted software sits on hosting names such as `freedesktop.org`. */
    private fun sameNameElsewhere(
        brand: Brand,
        site: Site,
    ): Boolean = !brand.word && !(brand.selfHosted && '.' in site.suffix)

    private fun matchSubdomain(
        entry: BrandIndex.Entry,
        sub: Subdomain,
    ): Match? {
        if (sub.labels.isEmpty()) return null
        val brand = entry.brand
        val ordinary = brand.word || brand.selfHosted || brand.brand.length < MIN_BRAND_LENGTH
        val named = sub.labels.any { it.text == brand.brand }
        val severity =
            when {
                (named && !ordinary) || spelledOut(entry, sub) -> Severity.DANGER
                brand.brand.length < MIN_BRAND_LENGTH -> null
                sub.labels.any { it.whole.looksLike(entry) } -> Severity.DANGER
                ordinary -> null
                sub.labels.any {
                    isUsedIn(
                        it,
                        brand,
                    ) ||
                        it.whole.typoEdits(brand) != null
                } -> Severity.CAUTION
                else -> null
            }
        return severity?.let {
            Match(
                if (it == Severity.DANGER) RANK_SUBDOMAIN else RANK_SUBDOMAIN_PART,
                finding(FindingKind.BRAND_IN_SUBDOMAIN, it, sub.text, entry),
            )
        }
    }

    private fun isUsedIn(
        label: Label,
        brand: Brand,
    ): Boolean =
        (label.hasPhishingWord && label.parts.any { it.text == brand.brand }) ||
            label.hidesInHyphens(brand) ||
            PhishingWords.joinedTo(brand, label.text)

    /**
     * One of the brand's own domains in front of someone else's (`apple.com.evil.top`, `apple.com-id.evil.top`), also
     * written with hyphens (`www-apple-com`). Whole names only: `start-ups-community` has `ups-com` in it, too, and
     * `start-ups.com` is another site. With hyphens the shortest addresses are ordinary words (`plan-g-co`,
     * `x-com-files`, `pin-it-now`), so those need a `www` or a phishing word beside them.
     */
    private fun spelledOut(
        entry: BrandIndex.Entry,
        sub: Subdomain,
    ): Boolean {
        val asWritten = ".${sub.text}."
        return entry.officialDomains.any { domain ->
            val withHyphens = domain.replace('.', '-')
            ".$domain." in asWritten ||
                ".$domain-" in asWritten ||
                sub.labels.any { label ->
                    "-$withHyphens-" in "-${label.text}-" &&
                        (domain.length > SHORT_ADDRESS_LENGTH || label.hasPhishingWord || label.text.startsWith("www-"))
                }
        }
    }

    private fun misspelledPart(
        label: Label,
        brand: Brand,
    ): Boolean = !brand.word && label.hasPhishingWord && label.parts.any { it.typoEdits(brand) != null }

    /** The brand as one hyphen-separated part; ordinary words and short names only next to a phishing word. */
    private fun hyphenUse(
        label: Label,
        entry: BrandIndex.Entry,
    ): Boolean {
        val brand = entry.brand
        if (label.parts.size < 2 || label.parts.none { it.text == brand.brand }) return false
        return (!brand.word && brand.brand.length >= MIN_BRAND_LENGTH) || label.hasPhishingWord
    }

    private fun finding(
        kind: FindingKind,
        severity: Severity,
        evidence: String,
        entry: BrandIndex.Entry,
    ) = Finding(kind, severity, evidence, relatedBrand = entry.brand.brand, relatedDomain = entry.mainDomain)

    private companion object {
        /** As long as `pin.it`; `ups.com` is longer. */
        const val SHORT_ADDRESS_LENGTH = 6

        const val RANK_CONFUSABLE = 0
        const val RANK_SAME = 1
        const val RANK_TYPO = 2 // plus the number of edits (0 to 2)
        const val RANK_SUBDOMAIN = 5
        const val RANK_NAME = 6 // before a misspelled part: paypal-login is paypal, not paypay
        const val RANK_TYPO_PART = 7
        const val RANK_SUBDOMAIN_PART = 8
    }
}
