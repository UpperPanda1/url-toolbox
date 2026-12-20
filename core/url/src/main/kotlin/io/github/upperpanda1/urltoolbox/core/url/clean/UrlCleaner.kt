package io.github.upperpanda1.urltoolbox.core.url.clean

import io.github.upperpanda1.urltoolbox.core.model.RemovedParam
import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.UrlParser

/**
 * The outcome of cleaning one link.
 *
 * @property url the cleaned link.
 * @property removed tracking parameters (and raw-rule matches) taken out of the final link.
 * @property unwrappedFrom the redirect wrapper the link was taken out of, if any.
 * @property blockedByProvider a ClearURLs "complete provider" (an ad or tracking host) that matched;
 *   the link is then left as it is.
 */
data class CleanResult(
    val url: String,
    val removed: List<RemovedParam>,
    val unwrappedFrom: String?,
    val blockedByProvider: String?,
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

    fun clean(url: ParsedHttpUrl): CleanResult {
        val original = url.toUrlString()
        var current = original
        var unwraps = 0
        while (true) {
            val outcome = cleanOnce(current)
            when (outcome) {
                is Pass.Redirect ->
                    if (unwraps < MAX_UNWRAPS) {
                        current = outcome.target
                        unwraps++
                        continue
                    } else {
                        // Too many wrappers: stop unwrapping and clean the link we have.
                        return cleanOnce(current, followRedirects = false).toResult(original, unwraps)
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
            is Pass.Cleaned -> CleanResult(url, removed, wrapper, null)
            is Pass.Blocked -> CleanResult(url, emptyList(), wrapper, provider)
            is Pass.Redirect -> error("redirects are resolved before building a result")
        }
    }

    private sealed interface Pass {
        data class Cleaned(
            val url: String,
            val removed: List<RemovedParam>,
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
        followRedirects: Boolean = true,
    ): Pass {
        var url = start
        val removed = mutableListOf<RemovedParam>()
        var stop: Pass? = null
        // The sequence is lazy, so each provider is matched against the link as cleaned so far.
        for (provider in providers.asSequence().filter { it.appliesTo(url) }) {
            stop = stopFor(provider, url, followRedirects)
            if (stop != null) break
            url = removeTrackingParams(provider, applyRawRules(provider, url, removed), removed)
        }
        return stop ?: Pass.Cleaned(url, removed)
    }

    /** A provider that blocks the link or unwraps it ends this pass. */
    private fun stopFor(
        provider: Provider,
        url: String,
        followRedirects: Boolean,
    ): Pass? =
        when {
            provider.completeProvider -> Pass.Blocked(url, provider.name)
            followRedirects -> provider.redirectTarget(url)?.let(::webLinkFrom)?.let { Pass.Redirect(it) }
            else -> null
        }

    private fun applyRawRules(
        provider: Provider,
        url: String,
        removed: MutableList<RemovedParam>,
    ): String =
        provider.rawRules.fold(url) { current, regex ->
            regex.findAll(current).forEach { removed += RemovedParam(it.value, "", provider.source) }
            regex.replace(current, "")
        }

    private fun removeTrackingParams(
        provider: Provider,
        url: String,
        removed: MutableList<RemovedParam>,
    ): String {
        val parts = LinkParts.split(url)
        val query = filterParams(parts.query, provider, removed)
        val fragment = filterParams(parts.fragment, provider, removed)
        return parts.copy(query = query, fragment = fragment).join()
    }

    /** Keeps the parameters no rule matches, untouched and in order; null when none are left. */
    private fun filterParams(
        params: String?,
        provider: Provider,
        removed: MutableList<RemovedParam>,
    ): String? {
        if (params.isNullOrEmpty()) return params
        val kept =
            params.split('&').filter { param ->
                val rawName = param.substringBefore('=')
                val name = percentDecode(rawName)
                val tracking =
                    rawName.isNotEmpty() &&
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

    /** Decodes a redirect target (repeatedly, as ClearURLs does) and keeps it only if it is a web link. */
    private fun webLinkFrom(encoded: String): String? {
        var decoded = encoded
        repeat(MAX_DECODE_PASSES) {
            val next = percentDecode(decoded)
            if (next == decoded) return@repeat
            decoded = next
        }
        return (UrlParser.parse(decoded) as? ParseResult.Http)?.url?.takeUnless { it.assumedScheme }?.toUrlString()
    }

    private companion object {
        const val MAX_UNWRAPS = 5
        const val MAX_DECODE_PASSES = 5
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
