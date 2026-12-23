package io.github.upperpanda1.urltoolbox.core.ui

import io.github.upperpanda1.urltoolbox.core.url.text.HiddenCharacters

/**
 * A link prepared for reading (ui-build-plan.md §4.7). The text is for display only: Copy and Share
 * always use the real link.
 *
 * @property text the link with word joiners inside the registrable domain, break opportunities after
 *   separators, and each hidden character replaced by a visible `U+XXXX` token.
 * @property domain where the registrable domain is in [text], or null when it isn't in the host.
 * @property hidden where each hidden-character token is in [text].
 * @property removed where the parts to cross out are in [text].
 */
data class UrlDisplay(
    val text: String,
    val domain: IntRange?,
    val hidden: List<IntRange>,
    val removed: List<IntRange> = emptyList(),
)

private const val WORD_JOINER = '\u2060'
private const val BREAK_OPPORTUNITY = '\u200B'
private const val SEPARATORS = "/?&=#"
private const val SCHEME_SEPARATOR = "://"

/**
 * Builds the [UrlDisplay] for [url]. [registrableDomain] is matched only at the end of the host, on a
 * label boundary and ignoring case, so the same name in a subdomain or the path is never bolded. [removed] are
 * ranges of [url] to cross out.
 */
fun urlDisplayString(
    url: String,
    registrableDomain: String?,
    removed: List<IntRange> = emptyList(),
): UrlDisplay {
    val domainSpan = registrableDomain?.let { domainSpan(url, it) }
    val out = StringBuilder(url.length * 2)
    val hidden = mutableListOf<IntRange>()
    // Where each character of the link ends up in the text.
    val shownAt = IntArray(url.length + 1)
    var domainStart = -1
    var domainEnd = -1
    var i = 0
    while (i < url.length) {
        val cp = url.codePointAt(i)
        shownAt[i] = out.length
        val next = i + Character.charCount(cp)
        val inDomain = domainSpan != null && i in domainSpan
        when {
            HiddenCharacters.isHidden(cp) -> {
                val token = HiddenCharacters.token(cp)
                hidden += out.length until out.length + token.length
                out.append(token)
            }
            inDomain -> {
                if (domainStart < 0) domainStart = out.length
                out.appendCodePoint(cp)
                domainEnd = out.length - 1
                if (next in domainSpan) out.append(WORD_JOINER)
            }
            else -> {
                out.appendCodePoint(cp)
                if (cp < Char.MAX_VALUE.code && cp.toChar() in SEPARATORS && next < url.length) {
                    out.append(BREAK_OPPORTUNITY)
                }
            }
        }
        i = next
    }
    val domain = if (domainStart >= 0) domainStart..domainEnd else null
    shownAt[url.length] = out.length
    return UrlDisplay(out.toString(), domain, hidden, removed.map { shownAt[it.first] until shownAt[it.last + 1] })
}

/** Where [domain] sits in [url]'s host, as indices into [url], or null when the host doesn't end with it. */
private fun domainSpan(
    url: String,
    domain: String,
): IntRange? {
    val host = hostSpan(url) ?: return null
    val hostText = url.substring(host)
    if (domain.isEmpty() || !hostText.endsWith(domain, ignoreCase = true)) return null
    val start = host.last + 1 - domain.length
    val onLabelBoundary = start == host.first || url[start - 1] == '.'
    return if (onLabelBoundary) start..host.last else null
}

/** The host between `//` (after any user info) and the port or path, or null for links with no `//`. */
private fun hostSpan(url: String): IntRange? {
    val slashes = url.indexOf(SCHEME_SEPARATOR)
    if (slashes < 0) return null
    val authorityStart = slashes + SCHEME_SEPARATOR.length
    val authorityEnd = url.indexOfAny(charArrayOf('/', '?', '#'), authorityStart).let { if (it < 0) url.length else it }
    val hostStart = url.lastIndexOf('@', authorityEnd - 1).let { if (it < authorityStart) authorityStart else it + 1 }
    // An IPv6 literal's colons end the "host" early, which is harmless: IP hosts have no registrable domain.
    val hostEnd = url.indexOf(':', hostStart).let { if (it < 0 || it >= authorityEnd) authorityEnd else it }
    return if (hostEnd > hostStart) hostStart until hostEnd else null
}
