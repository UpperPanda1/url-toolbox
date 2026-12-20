package io.github.upperpanda1.urltoolbox.core.url.clean

/** The rule sets shipped with the app: the pinned ClearURLs snapshot, then our own overrides. */
object BundledRules {
    /** ClearURLs first, so `urltoolbox.json` can override a provider by giving the same name. */
    fun load(): List<RuleSet> =
        listOf(
            RuleSet.parse("clearurls", resource("/rules/clearurls.min.json")),
            RuleSet.parse("urltoolbox", resource("/rules/urltoolbox.json")),
        )

    private fun resource(path: String): String =
        checkNotNull(BundledRules::class.java.getResourceAsStream(path)) { "$path missing" }
            .bufferedReader()
            .use { it.readText() }
}
