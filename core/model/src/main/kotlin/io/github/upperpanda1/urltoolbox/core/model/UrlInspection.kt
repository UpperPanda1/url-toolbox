package io.github.upperpanda1.urltoolbox.core.model

/** How serious one finding is. Ordered from least to most serious; scoring compares ordinals. */
enum class Severity { INFO, CAUTION, DANGER }

/**
 * The overall answer for a link, best to worst. [LOOKS_OKAY] is the best an untraced https link can
 * get; [SAFE] is only reachable after tracing redirects (url-safety-engine.md §6). [UNKNOWN] is a link that
 * hides its destination: nothing is wrong with what can be seen, but that isn't where it goes.
 */
enum class Verdict { SAFE, LOOKS_OKAY, UNKNOWN, CAUTION, DANGER }

/** What a finding is about (url-safety-engine.md §3). */
enum class FindingKind {
    NON_HTTP_SCHEME,
    PLAIN_HTTP,
    USERINFO_DECEPTION,
    IP_LITERAL_HOST,
    PRIVATE_ADDRESS,
    NON_STANDARD_PORT,
    PUNYCODE_HOST,
    MIXED_SCRIPT_LABEL,
    CONFUSABLE_LOOKALIKE,
    TYPOSQUAT,
    BRAND_IN_SUBDOMAIN,

    /** A brand's real name, spelled right, on an address that isn't one of the brand's own. */
    BRAND_NAME,
    INVISIBLE_OR_BIDI_CHARS,
    ENCODED_HOST_OR_PATH_TRICKS,
    EXCESSIVE_SUBDOMAINS,

    /** The name reads as if it ended sooner than it does: `usps.com-track.top` is on `com-track.top`. */
    FAKE_ENDING,
    VERY_LONG_URL,
    KNOWN_SHORTENER,

    /** Opening it lets another device into the person's account, as the login codes of messengers do. */
    DEVICE_LOGIN,

    /** A redirect wrapper whose destination could not be read, so only the wrapper was checked. */
    UNREADABLE_REDIRECT,

    /** Something went wrong while checking, so the result is incomplete. */
    CHECK_INCOMPLETE,

    /** Tracing: the last page redirects with a script, so where it leads can't be seen. */
    SCRIPT_REDIRECT,

    /** Tracing: an https hop sent the browser on over plain http. */
    HTTPS_DOWNGRADE,

    /** Tracing: a hop's TLS certificate couldn't be verified, so tracing stopped there. */
    TLS_PROBLEM,

    /** Tracing: the chain was longer than the hop limit. */
    TOO_MANY_REDIRECTS,

    /** Tracing: a hop sent the browser back to a link already visited. */
    REDIRECT_LOOP,

    /** Security scanners that the person asked know the link; the evidence is how many of how many, as in `7/80`. */
    SCANNERS_FLAG_IT,

    /** The register of its ending says that the site was registered only days ago; the evidence is the site. */
    NEW_SITE,
}

/**
 * One thing the engine noticed.
 *
 * @property evidence the part of the link that triggered it, shown to the reader.
 * @property relatedBrand the brand a lookalike imitates, if any, as the engine matches it (`paypal`).
 * @property relatedDomain that brand's own address (`paypal.com`), which is how the reader is told
 *   which brand it is.
 */
data class Finding(
    val kind: FindingKind,
    val severity: Severity,
    val evidence: String,
    val relatedBrand: String? = null,
    val relatedDomain: String? = null,
)

/** A tracking parameter that cleaning removed, and the rule set that matched it. */
data class RemovedParam(
    val name: String,
    val value: String,
    val ruleSource: String,
)

/**
 * The result of inspecting some text offline.
 *
 * @property input the text that was inspected.
 * @property url the link found in it, or null when there was none.
 * @property matchedText the link exactly as written in [input], or null when there was none.
 * @property assumedScheme true when the link had no scheme and https was assumed.
 * @property cleanedUrl the link with tracking parameters removed and redirect wrappers unwrapped.
 * @property unwrappedFrom the wrapper link (such as a search engine's redirect) the link was taken out of.
 * @property registrableDomain the domain a person registers (`bank.co.uk`), from the Public Suffix List.
 * @property unicodeHost the host as people read it, after decoding punycode.
 * @property verdict null when no link was found.
 */
data class UrlInspection(
    val input: String,
    val url: String?,
    val matchedText: String?,
    val assumedScheme: Boolean,
    val cleanedUrl: String?,
    val removedParams: List<RemovedParam>,
    val unwrappedFrom: String?,
    val registrableDomain: String?,
    val unicodeHost: String?,
    val findings: List<Finding>,
    val verdict: Verdict?,
)
