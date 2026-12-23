package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.ShortenBlock
import io.github.upperpanda1.urltoolbox.core.ui.shortenBlock

/** What the field holds, as far as shortening goes. */
sealed interface LinkToShorten {
    /** The field is empty. */
    data object Nothing : LinkToShorten

    data object NoLink : LinkToShorten

    /**
     * @property block why no service can shorten it, or null when one can.
     * @property link exactly what the service gets: cleaned, and taken out of a redirect.
     */
    data class Found(
        val inspection: UrlInspection,
        val block: ShortenBlock? = inspection.shortenBlock(),
    ) : LinkToShorten {
        val link: String = inspection.cleanedUrl ?: inspection.url.orEmpty()
    }
}

/** @param links the links in [text], in any order; the first one in the text is meant, not the most worrying one. */
fun firstLinkIn(
    text: String,
    links: List<UrlInspection>,
): LinkToShorten =
    links
        .filter { it.url != null }
        .minByOrNull { link -> link.matchedText?.let(text::indexOf)?.takeIf { it >= 0 } ?: Int.MAX_VALUE }
        ?.let { LinkToShorten.Found(it) } ?: LinkToShorten.NoLink
