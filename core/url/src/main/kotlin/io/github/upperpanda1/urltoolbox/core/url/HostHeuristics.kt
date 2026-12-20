package io.github.upperpanda1.urltoolbox.core.url

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val IPV4_DOTS = 3

/**
 * Whether text without a scheme is plausibly a web address: its host ends in a real top-level domain
 * and has a registrable domain (so `notes.txt` and `e.g` are not links), or is an IP address.
 * The Public Suffix List's default rule treats unknown endings as suffixes, so the TLD is checked
 * against [Tlds] as well. Text with an `@` before any path is an e-mail address, not a link.
 */
internal fun schemeLessHttpUrl(text: String): HttpUrl? {
    val beforePath = text.substringBefore('/').substringBefore('?').substringBefore('#')
    val url =
        if (text.isEmpty() || text.any { it.isWhitespace() } || '@' in beforePath) {
            null
        } else {
            "https://$text".toHttpUrlOrNull()
        }
    return url?.takeIf {
        val host = it.host.trimEnd('.')
        isIpLiteral(host) || (it.topPrivateDomain() != null && Tlds.contains(host.substringAfterLast('.')))
    }
}

internal fun isIpLiteral(host: String): Boolean =
    ':' in host ||
        (host.isNotEmpty() && host.all { it.isDigit() || it == '.' } && host.count { it == '.' } == IPV4_DOTS)
