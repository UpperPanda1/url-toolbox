package io.github.upperpanda1.urltoolbox.core.ui

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection

/** Why no service can shorten a link. */
enum class ShortenBlock {
    /** `mailto:` and the like. */
    NotWeb,

    /** On a known shortener. is.gd's terms forbid links to other shorteners, and a chain hides where it ends. */
    AlreadyShort,

    /** Nobody outside the person's own network could open the short link, and its name would be given away. */
    HomeNetwork,
}

/** Null when the link can be shortened. The one rule for the Make tab and for "Shorten" on every result. */
fun UrlInspection.shortenBlock(): ShortenBlock? {
    fun has(kind: FindingKind) = findings.any { it.kind == kind }
    return when {
        cleanedUrl == null -> ShortenBlock.NotWeb
        has(FindingKind.KNOWN_SHORTENER) -> ShortenBlock.AlreadyShort
        has(FindingKind.PRIVATE_ADDRESS) -> ShortenBlock.HomeNetwork
        else -> null
    }
}
