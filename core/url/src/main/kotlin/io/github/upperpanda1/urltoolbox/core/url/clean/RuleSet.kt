package io.github.upperpanda1.urltoolbox.core.url.clean

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A named set of cleaning rules in the ClearURLs format (github.com/ClearURLs/Rules). Regexes are
 * compiled case-insensitively on first use; a provider whose pattern doesn't compile is skipped.
 */
class RuleSet internal constructor(
    val name: String,
    internal val providers: List<Provider>,
) {
    /** Provider names in rule order. */
    fun providerNames(): List<String> = providers.map { it.name }

    /** Patterns that failed to compile, as `provider: pattern`; empty for a healthy rule set. */
    fun compileErrors(): List<String> = providers.flatMap { it.compileErrors() }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses a ClearURLs-format JSON document (`{"providers":{...}}`). */
        fun parse(
            name: String,
            json: String,
        ): RuleSet {
            val document = this.json.decodeFromString<RulesDocument>(json)
            return RuleSet(name, document.providers.map { (providerName, spec) -> Provider(name, providerName, spec) })
        }
    }
}

@Serializable
internal data class RulesDocument(
    val providers: Map<String, ProviderSpec> = emptyMap(),
)

/** One ClearURLs provider, field for field. */
@Serializable
internal data class ProviderSpec(
    val urlPattern: String,
    val completeProvider: Boolean = false,
    val rules: List<String> = emptyList(),
    val rawRules: List<String> = emptyList(),
    val referralMarketing: List<String> = emptyList(),
    val exceptions: List<String> = emptyList(),
    val redirections: List<String> = emptyList(),
    val forceRedirection: Boolean = false,
)

/** A provider with its regexes compiled lazily. */
internal class Provider(
    ruleSetName: String,
    val name: String,
    private val spec: ProviderSpec,
) {
    val source = "$ruleSetName:$name"
    val completeProvider get() = spec.completeProvider

    private val urlPattern by lazy { compile(spec.urlPattern) }
    private val exceptions by lazy { spec.exceptions.mapNotNull(::compile) }
    private val redirections by lazy { spec.redirections.mapNotNull(::compile) }
    val rawRules by lazy { spec.rawRules.mapNotNull(::compile) }

    /** All parameter rules (and, separately, referral-marketing rules) as one whole-name regex each. */
    private val paramRules by lazy { fullMatch(spec.rules) }
    private val referralRules by lazy { fullMatch(spec.referralMarketing) }

    /** Whether this provider applies: its pattern matches and none of its exceptions do. */
    fun appliesTo(url: String): Boolean =
        urlPattern?.containsMatchIn(url) == true && exceptions.none { it.containsMatchIn(url) }

    /** The first redirection capture (still encoded), if this URL is a known redirect wrapper. */
    fun redirectTarget(url: String): String? =
        redirections.firstNotNullOfOrNull { regex ->
            regex
                .find(url)
                ?.groupValues
                ?.getOrNull(1)
                ?.takeIf { it.isNotEmpty() }
        }

    fun isTrackingParam(
        name: String,
        includeReferral: Boolean,
    ): Boolean = paramRules?.matches(name) == true || (includeReferral && referralRules?.matches(name) == true)

    fun compileErrors(): List<String> =
        (
            listOf(spec.urlPattern) + spec.exceptions + spec.redirections + spec.rawRules + spec.rules +
                spec.referralMarketing
        ).filter { compile(it) == null }
            .map { "$name: $it" }

    private fun fullMatch(rules: List<String>): Regex? =
        rules
            .filter { compile(it) != null }
            .takeIf { it.isNotEmpty() }
            ?.let { compile(it.joinToString("|", prefix = "^(?:", postfix = ")$") { rule -> "(?:$rule)" }) }

    private fun compile(pattern: String): Regex? = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
}
