package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl

/** Plain HTTP. Scheme-less links are parsed as https, so only a link that says http counts. */
object SchemeAnalyzer : Analyzer {
    override fun analyze(url: ParsedHttpUrl): List<Finding> =
        if (url.scheme == "http") {
            listOf(Finding(FindingKind.PLAIN_HTTP, Severity.CAUTION, "http://"))
        } else {
            emptyList()
        }
}
