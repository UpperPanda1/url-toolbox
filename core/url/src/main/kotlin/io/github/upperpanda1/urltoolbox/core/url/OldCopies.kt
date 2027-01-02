package io.github.upperpanda1.urltoolbox.core.url

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * The page of the Internet Archive that lists the days on which it kept [link], or null when that is no web link. Name
 * and password and what follows `#` are left out: they are nobody else's business, and no page depends on them.
 */
fun oldCopiesOf(link: String): String? =
    link
        .toHttpUrlOrNull()
        ?.newBuilder()
        ?.username("")
        ?.password("")
        ?.fragment(null)
        ?.build()
        ?.let { "https://web.archive.org/web/*/$it" }
