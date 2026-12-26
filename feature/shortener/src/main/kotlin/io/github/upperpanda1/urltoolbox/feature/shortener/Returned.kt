package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.ui.ShortenBlock

/** What the person brought back from a website that shortens links (ui-build-plan.md §10.5). */
sealed interface Returned {
    data object Nothing : Returned

    data object NoLink : Returned

    /** The link that was to be shortened: probably still on the clipboard. */
    data object LongLink : Returned

    data class ShortLink(
        val url: String,
    ) : Returned
}

/**
 * What [found] is as the short link for [longLink]. Its host says nothing, because people can have their own there; but
 * a link that only works at home can't be one.
 */
internal fun returned(
    found: LinkToShorten,
    longLink: String,
): Returned =
    when (found) {
        LinkToShorten.Nothing -> Returned.Nothing
        LinkToShorten.NoLink -> Returned.NoLink
        is LinkToShorten.Found -> {
            val url = found.inspection.url
            when {
                url == null || found.block == ShortenBlock.NotWeb || found.block == ShortenBlock.HomeNetwork ->
                    Returned.NoLink
                url == longLink || found.link == longLink -> Returned.LongLink
                else -> Returned.ShortLink(url)
            }
        }
    }
