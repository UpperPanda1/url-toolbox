package io.github.upperpanda1.urltoolbox.core.url

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * The host of a web link, or null when [url] isn't one. Read as browsers read links: `java.net.URI` has no
 * host for links with a `|`, a lone `%` or an underscore in the name, all of which open fine.
 */
fun webHostOf(url: String): String? = url.toHttpUrlOrNull()?.host
