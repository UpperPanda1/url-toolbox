package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.UrlParser

internal fun parsed(url: String): ParsedHttpUrl =
    (UrlParser.parse(url) as? ParseResult.Http)?.url ?: error("not a web link: $url")

internal fun Analyzer.findingsFor(url: String): List<Finding> = analyze(parsed(url))

/** Asserts [kind] is reported at [severity] for every positive case and absent for every negative one. */
internal fun Analyzer.check(
    kind: FindingKind,
    severity: Severity,
    positives: List<String>,
    negatives: List<String>,
) {
    for (url in positives) {
        val found = findingsFor(url).filter { it.kind == kind }
        check(found.isNotEmpty()) { "$kind expected for $url, got ${findingsFor(url)}" }
        check(found.all { it.severity == severity }) { "$kind for $url should be $severity, got $found" }
    }
    for (url in negatives) {
        val found = findingsFor(url).filter { it.kind == kind }
        check(found.isEmpty()) { "$kind not expected for $url, got $found" }
    }
}
