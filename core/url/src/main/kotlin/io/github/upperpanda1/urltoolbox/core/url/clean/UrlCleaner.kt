package io.github.upperpanda1.urltoolbox.core.url.clean

import io.github.upperpanda1.urltoolbox.core.model.RemovedParam
import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.UrlParser
import java.util.Base64

/**
 * The outcome of cleaning one link.
 *
 * @property url the cleaned link.
 * @property removed tracking parameters (and raw-rule matches) taken out of the final link.
 * @property unwrappedFrom the redirect wrapper the link was taken out of, if any.
 * @property blockedByProvider a ClearURLs "complete provider" (an ad or tracking host) that matched;
 *   the link is then left as it is.
 * @property unreadableRedirect the decoded destination of a redirect wrapper that is not a web link
 *   (`//host`, `javascript:`, a broken link); the wrapper is then left as it is.
 */
data class CleanResult(
    val url: String,
    val removed: List<RemovedParam>,
    val unwrappedFrom: String?,
    val blockedByProvider: String?,
    val unreadableRedirect: String? = null,
)

/**
 * Removes tracking parameters following the ClearURLs rule semantics, keeping every other part of
 * the link exactly as written. Later rule sets replace earlier providers with the same name.
 */
class UrlCleaner(
    ruleSets: List<RuleSet>,
    private val removeReferralMarketing: Boolean = true,
) {
    private val providers: List<Provider> =
        LinkedHashMap<String, Provider>()
            .apply {
                ruleSets.flatMap { it.providers }.forEach { put(it.name, it) }
            }.values
            .toList()

    /**
     * Cleans [url]. Names in [keep] (parameter names, or the text a raw rule matched) are left in
     * place, which is how the reader puts a removed part back. With [unwrap] off, a redirect wrapper is
     * cleaned like any other link instead of being replaced by its target.
     */
    fun clean(
        url: ParsedHttpUrl,
        keep: Set<String> = emptySet(),
        unwrap: Boolean = true,
    ): CleanResult {
        val original = url.toUrlString()
        if (!unwrap) return cleanOnce(original, keep, followRedirects = false).toResult(original, unwraps = 0)
        var current = original
        var unwraps = 0
        while (true) {
            val outcome = cleanOnce(current, keep)
            when (outcome) {
                is Pass.Redirect ->
                    if (unwraps < MAX_UNWRAPS) {
                        current = outcome.target
                        unwraps++
                        continue
                    } else {
                        // Too many wrappers: stop unwrapping and clean the link we have.
                        return cleanOnce(current, keep, followRedirects = false).toResult(original, unwraps)
                    }
                else -> return outcome.toResult(original, unwraps)
            }
        }
    }

    private fun Pass.toResult(
        original: String,
        unwraps: Int,
    ): CleanResult {
        val wrapper = original.takeIf { unwraps > 0 }
        return when (this) {
            is Pass.Cleaned -> CleanResult(url, removed, wrapper, null, unreadableRedirect)
            is Pass.Blocked -> CleanResult(url, emptyList(), wrapper, provider)
            is Pass.Redirect -> error("redirects are resolved before building a result")
        }
    }

    private sealed interface Pass {
        data class Cleaned(
            val url: String,
            val removed: List<RemovedParam>,
            val unreadableRedirect: String? = null,
        ) : Pass

        data class Redirect(
            val target: String,
        ) : Pass

        data class Blocked(
            val url: String,
            val provider: String,
        ) : Pass
    }

    private fun cleanOnce(
        start: String,
        keep: Set<String>,
        followRedirects: Boolean = true,
    ): Pass {
        var url = start
        val removed = mutableListOf<RemovedParam>()
        var stop: Pass? = null
        var unreadable: String? = null
        // The sequence is lazy, so each provider is matched against the link as cleaned so far.
        for (provider in providers.asSequence().filter { it.appliesTo(url) }) {
            val target = if (followRedirects && !provider.completeProvider) provider.redirectTarget(url) else null
            val webLink = target?.let(::webLinkFrom)
            if (target != null && webLink == null) unreadable = unreadable ?: fullyDecoded(target)
            stop =
                when {
                    provider.completeProvider -> Pass.Blocked(url, provider.name)
                    webLink != null -> Pass.Redirect(webLink)
                    else -> null
                }
            if (stop != null) break
            url = removeTrackingParams(provider, applyRawRules(provider, url, removed, keep), removed, keep)
        }
        return stop ?: Pass.Cleaned(url, removed, unreadable)
    }

    private fun applyRawRules(
        provider: Provider,
        url: String,
        removed: MutableList<RemovedParam>,
        keep: Set<String>,
    ): String =
        provider.rawRules.fold(url) { current, regex ->
            regex.replace(current) { match ->
                if (match.value in keep) {
                    match.value
                } else {
                    removed += RemovedParam(match.value, "", provider.source)
                    ""
                }
            }
        }

    private fun removeTrackingParams(
        provider: Provider,
        url: String,
        removed: MutableList<RemovedParam>,
        keep: Set<String>,
    ): String {
        val parts = LinkParts.split(url)
        val query = filterParams(parts.query, provider, removed, keep)
        val fragment = filterParams(parts.fragment, provider, removed, keep)
        return parts.copy(query = query, fragment = fragment).join()
    }

    /** Keeps the parameters no rule matches, untouched and in order; null when none are left. */
    private fun filterParams(
        params: String?,
        provider: Provider,
        removed: MutableList<RemovedParam>,
        keep: Set<String>,
    ): String? {
        if (params.isNullOrEmpty()) return params
        val kept =
            params.split('&').filter { param ->
                val rawName = param.substringBefore('=')
                val name = percentDecode(rawName)
                val tracking =
                    rawName.isNotEmpty() &&
                        name !in keep &&
                        (
                            provider.isTrackingParam(name, removeReferralMarketing) ||
                                provider.isTrackingParam(rawName, removeReferralMarketing)
                        )
                if (tracking) {
                    val value = if ('=' in param) percentDecode(param.substringAfter('=')) else ""
                    removed += RemovedParam(name, value, provider.source)
                }
                !tracking
            }
        return kept.joinToString("&").ifEmpty { null }
    }

    /**
     * The web link a redirect target stands for. A redirector decodes a query value once, so the first
     * decode that gives a web link wins; decoding further could hide a trick the browser would see
     * (`paypal.com%2F@evil.com` is a link to evil.com). A target encoded twice is decoded again until it reads.
     * Bing writes the target in base64, and Google's AMP links leave out `https://`.
     */
    private fun webLinkFrom(encoded: String): String? =
        decodings(encoded).firstNotNullOfOrNull { webLinkOrNull(it, schemeOptional = false) }
            ?: base64Decoded(encoded)?.let { webLinkOrNull(it, schemeOptional = false) }
            ?: webLinkOrNull(percentDecode(encoded), schemeOptional = true)

    /** A target that starts with a slash isn't a name without a scheme, so it never counts as one. */
    private fun webLinkOrNull(
        text: String,
        schemeOptional: Boolean,
    ): String? =
        (UrlParser.parse(text) as? ParseResult.Http)
            ?.url
            ?.takeIf { !it.assumedScheme || (schemeOptional && text.first() !in "/\\") }
            ?.toUrlString()

    private fun base64Decoded(text: String): String? =
        if (text.startsWith(BASE64_HTTP)) {
            runCatching { String(Base64.getUrlDecoder().decode(text), Charsets.UTF_8) }.getOrNull()
        } else {
            null
        }

    /** A target decoded as far as it goes, to show the reader what a wrapper points at. */
    private fun fullyDecoded(encoded: String): String = decodings(encoded).last()

    /** The text after one decode, two, and so on, while decoding still changes it (at most five). */
    private fun decodings(encoded: String): Sequence<String> =
        generateSequence(percentDecode(encoded)) { previous ->
            percentDecode(previous).takeIf { it != previous }
        }.take(MAX_DECODE_PASSES)

    private companion object {
        const val MAX_UNWRAPS = 5
        const val MAX_DECODE_PASSES = 5

        /** What `http` looks like at the start of base64 text. */
        const val BASE64_HTTP = "aHR0c"
    }
}

/** A link split into the part before `?`, the query and the fragment, without re-encoding anything. */
internal data class LinkParts(
    val base: String,
    val query: String?,
    val fragment: String?,
) {
    fun join(): String =
        buildString {
            append(base)
            if (query != null) append('?').append(query)
            if (fragment != null) append('#').append(fragment)
        }

    companion object {
        fun split(url: String): LinkParts {
            val hash = url.indexOf('#')
            val beforeHash = if (hash >= 0) url.substring(0, hash) else url
            val fragment = if (hash >= 0) url.substring(hash + 1) else null
            val question = beforeHash.indexOf('?')
            return if (question >= 0) {
                LinkParts(beforeHash.substring(0, question), beforeHash.substring(question + 1), fragment)
            } else {
                LinkParts(beforeHash, null, fragment)
            }
        }
    }
}
