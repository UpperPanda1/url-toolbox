package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/**
 * What a site's age adds to a check (url-safety-engine.md §5): a caution in its first [NEW_DAYS] days, when many scam
 * sites are at work, and nothing after that. An old site proves nothing, because old sites get broken into.
 */
fun AgeAnswer.finding(site: String): Finding? =
    if (this is AgeAnswer.Registered && daysAgo < NEW_DAYS) {
        Finding(FindingKind.NEW_SITE, Severity.CAUTION, site)
    } else {
        null
    }

/** Past its first month and still young for a shop or a bank. That is said, and changes no verdict. */
val AgeAnswer.Registered.isYoung: Boolean get() = daysAgo in NEW_DAYS until YOUNG_DAYS

/**
 * This verdict, or a worse one because of a [new] site. A new site that imitates another, going by what else was found
 * ([beside]), has no honest explanation; one without https has: a page somebody is just building.
 */
fun Verdict.withNewSite(
    new: Finding?,
    beside: List<Finding>,
): Verdict =
    when {
        new == null -> this
        beside.any { it.severity >= Severity.CAUTION && it.kind in IMITATIONS } -> Verdict.DANGER
        else -> maxOf(this, Verdict.CAUTION)
    }

private val IMITATIONS =
    setOf(
        FindingKind.CONFUSABLE_LOOKALIKE,
        FindingKind.TYPOSQUAT,
        FindingKind.BRAND_IN_SUBDOMAIN,
        FindingKind.BRAND_NAME,
        FindingKind.FAKE_ENDING,
        // A caution only when its letters pass for Latin ones.
        FindingKind.PUNYCODE_HOST,
    )

private const val NEW_DAYS = 30L
private const val YOUNG_DAYS = 183L
