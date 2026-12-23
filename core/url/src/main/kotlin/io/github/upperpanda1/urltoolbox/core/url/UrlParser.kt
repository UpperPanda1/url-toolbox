package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.url.text.toUnicodeHost
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** What a candidate link turned out to be. */
sealed interface ParseResult {
    /** A web link the engine can clean and analyse. */
    data class Http(
        val url: ParsedHttpUrl,
    ) : ParseResult

    /** A link with another scheme (`mailto:`, `javascript:` and so on); [scheme] is lower case. */
    data class Other(
        val scheme: String,
        val raw: String,
    ) : ParseResult

    /** Not a link. */
    data object Invalid : ParseResult
}

/**
 * A parsed web link. Query parameters and the fragment are kept exactly as written (percent-encoded),
 * so cleaning can remove some and leave the rest untouched.
 *
 * @property raw the candidate text as given, including any invisible characters.
 * @property asciiHost the host in lower-case ASCII (punycode for international names), no trailing dot.
 * @property unicodeHost the host as people read it.
 * @property userInfo `user` or `user:password` before an `@`, if any.
 * @property query name and value pairs as written; the value is null for a bare `?flag`.
 * @property registrableDomain from the Public Suffix List; null for IP addresses and bare suffixes.
 */
@Suppress("LongParameterList") // A value type: every parameter is a public property.
class ParsedHttpUrl internal constructor(
    val raw: String,
    val scheme: String,
    val userInfo: String?,
    val asciiHost: String,
    val unicodeHost: String,
    val port: Int,
    val isDefaultPort: Boolean,
    val path: String,
    val query: List<Pair<String, String?>>,
    val fragment: String?,
    val assumedScheme: Boolean,
    val registrableDomain: String?,
    internal val httpUrl: HttpUrl,
) {
    /** The canonical link text. */
    fun toUrlString(): String = httpUrl.toString()

    override fun toString(): String = "ParsedHttpUrl(${toUrlString()}, assumedScheme=$assumedScheme)"
}

/** Turns one candidate (from [UrlExtractor]) into a [ParseResult]. Never throws. */
object UrlParser {
    private val schemePrefix = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val wrapperPairs = listOf('<' to '>', '"' to '"', '\'' to '\'')

    fun parse(candidate: String): ParseResult {
        val text = unwrap(candidate.take(MAX_INPUT_CHARS).trim { it <= ' ' })
        if (text.isEmpty()) return ParseResult.Invalid
        val scheme =
            schemePrefix
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.lowercase()
        return when {
            scheme == "http" || scheme == "https" ->
                text.toHttpUrlOrNull()?.let { ParseResult.Http(build(text, it, assumedScheme = false)) }
                    ?: ParseResult.Invalid
            scheme != null && (scheme in KNOWN_OTHER_SCHEMES || text.startsWith("$scheme://", ignoreCase = true)) ->
                ParseResult.Other(scheme, text)
            else ->
                schemeLessHttpUrl(text)?.let { ParseResult.Http(build(text, it, assumedScheme = true)) }
                    ?: ParseResult.Invalid
        }
    }

    private fun unwrap(text: String): String {
        for ((open, close) in wrapperPairs) {
            if (text.length >= 2 && text.first() == open && text.last() == close) {
                return text.substring(1, text.length - 1).trim()
            }
        }
        return text
    }

    private fun build(
        raw: String,
        parsed: HttpUrl,
        assumedScheme: Boolean,
    ): ParsedHttpUrl {
        val host = parsed.host.trimEnd('.')
        val url = if (host != parsed.host) parsed.newBuilder().host(host).build() else parsed
        val userInfo =
            when {
                url.encodedUsername.isEmpty() && url.encodedPassword.isEmpty() -> null
                url.encodedPassword.isEmpty() -> url.encodedUsername
                else -> "${url.encodedUsername}:${url.encodedPassword}"
            }
        return ParsedHttpUrl(
            raw = raw,
            scheme = url.scheme,
            userInfo = userInfo,
            asciiHost = url.host,
            unicodeHost = if (isIpLiteral(url.host)) url.host else toUnicodeHost(url.host),
            port = url.port,
            isDefaultPort = url.port == HttpUrl.defaultPort(url.scheme),
            path = url.encodedPath,
            query = encodedQueryPairs(url.encodedQuery),
            fragment = url.encodedFragment,
            assumedScheme = assumedScheme,
            registrableDomain = url.topPrivateDomain(),
            httpUrl = url,
        )
    }

    private fun encodedQueryPairs(query: String?): List<Pair<String, String?>> {
        if (query.isNullOrEmpty()) return emptyList()
        return query.split('&').filter { it.isNotEmpty() }.map { part ->
            val eq = part.indexOf('=')
            if (eq < 0) part to null else part.substring(0, eq) to part.substring(eq + 1)
        }
    }
}
