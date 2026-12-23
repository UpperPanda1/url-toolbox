package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl

/**
 * Known link shorteners: the link hides its destination, so tracing it is worth offering. The service's own
 * front page (no path) hides nothing.
 */
class ShortenerAnalyzer(
    private val hosts: Set<String>,
) : Analyzer {
    override fun analyze(url: ParsedHttpUrl): List<Finding> {
        val host = url.asciiHost.removePrefix("www.")
        return if (host in hosts &&
            url.path != "/"
        ) {
            listOf(Finding(FindingKind.KNOWN_SHORTENER, Severity.INFO, host))
        } else {
            emptyList()
        }
    }

    companion object {
        /** The curated list in `lists/shorteners.txt`. */
        fun bundledHosts(): Set<String> {
            val stream =
                checkNotNull(ShortenerAnalyzer::class.java.getResourceAsStream("/lists/shorteners.txt")) {
                    "shorteners.txt missing"
                }
            return stream.bufferedReader().useLines { lines ->
                lines.map { it.trim().lowercase() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
            }
        }

        fun bundled(): ShortenerAnalyzer = ShortenerAnalyzer(bundledHosts())
    }
}
