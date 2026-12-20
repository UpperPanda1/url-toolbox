package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.analyze.Analyzer
import io.github.upperpanda1.urltoolbox.core.url.analyze.CharacterAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.clean.UrlCleaner

/**
 * The offline engine: finds the first link in some text, cleans it, analyses the cleaned (and
 * unwrapped) link, and scores it. Never touches the network.
 */
class UrlInspector(
    private val cleaner: UrlCleaner,
    private val analyzers: List<Analyzer>,
) {
    fun inspectOffline(input: String): UrlInspection {
        val text = input.take(MAX_INPUT_CHARS)
        val parsed =
            UrlExtractor
                .extract(text)
                .asSequence()
                .map(UrlParser::parse)
                .firstOrNull { it != ParseResult.Invalid }
        return when (parsed) {
            is ParseResult.Http -> inspectWeb(input, parsed.url)
            is ParseResult.Other -> inspectOther(input, parsed)
            else -> UrlInspection(input, null, false, null, emptyList(), null, null, null, emptyList(), null)
        }
    }

    private fun inspectWeb(
        input: String,
        original: ParsedHttpUrl,
    ): UrlInspection {
        val cleaned = cleaner.clean(original)
        val destination = (UrlParser.parse(cleaned.url) as? ParseResult.Http)?.url ?: original
        // The cleaned link is canonical, so hidden characters only survive in the original text.
        val findings =
            (analyzers.flatMap { it.analyze(destination) } + CharacterAnalyzer.analyze(original))
                .distinct()
                .sortedByDescending { it.severity }
        return UrlInspection(
            input = input,
            url = original.toUrlString(),
            assumedScheme = original.assumedScheme,
            cleanedUrl = cleaned.url,
            removedParams = cleaned.removed,
            unwrappedFrom = cleaned.unwrappedFrom,
            registrableDomain = destination.registrableDomain,
            unicodeHost = destination.unicodeHost,
            findings = findings,
            verdict = VerdictScorer.score(findings, isHttps = destination.scheme == "https"),
        )
    }

    /** Non-web links: dangerous schemes are never opened; others (mailto:, WIFI:) are just information. */
    private fun inspectOther(
        input: String,
        other: ParseResult.Other,
    ): UrlInspection {
        val dangerous = other.scheme in DANGEROUS_SCHEMES
        val finding =
            Finding(
                FindingKind.NON_HTTP_SCHEME,
                if (dangerous) Severity.DANGER else Severity.INFO,
                "${other.scheme}:",
            )
        return UrlInspection(
            input = input,
            url = other.raw,
            assumedScheme = false,
            cleanedUrl = null,
            removedParams = emptyList(),
            unwrappedFrom = null,
            registrableDomain = null,
            unicodeHost = null,
            findings = listOf(finding),
            verdict = if (dangerous) Verdict.DANGER else Verdict.LOOKS_OKAY,
        )
    }

    private companion object {
        val DANGEROUS_SCHEMES = setOf("javascript", "vbscript", "data", "file", "intent", "content", "blob")
    }
}
