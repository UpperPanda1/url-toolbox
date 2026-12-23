package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.analyze.Analyzer
import io.github.upperpanda1.urltoolbox.core.url.analyze.CharacterAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.clean.CleanResult
import io.github.upperpanda1.urltoolbox.core.url.clean.UrlCleaner

/**
 * The offline engine: finds the first link in some text, cleans it, analyses the cleaned (and
 * unwrapped) link, and scores it. Never touches the network, and never throws: the text comes from
 * QR codes and other apps, so a failure inside a check gives a CAUTION result instead of a crash.
 */
class UrlInspector(
    private val cleaner: UrlCleaner,
    private val analyzers: List<Analyzer>,
) {
    /**
     * Inspects the first link in [input]. Parameters named in [keep] are left in (the reader's "Put back").
     *
     * Third-party cleaning rules run on java.util.regex, which can overflow the stack on hostile input,
     * so StackOverflowError is caught along with any RuntimeException. The exception itself is dropped
     * on purpose: its message can hold the link, and release builds never log links.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun inspectOffline(
        input: String,
        keep: Set<String> = emptySet(),
    ): UrlInspection {
        var found: ParsedHttpUrl? = null
        return try {
            val text = input.take(MAX_INPUT_CHARS)
            val parsed =
                UrlExtractor
                    .extract(text)
                    .asSequence()
                    .map(UrlParser::parse)
                    .firstOrNull { it != ParseResult.Invalid }
            when (parsed) {
                is ParseResult.Http -> inspectWeb(input, parsed.url.also { found = it }, keep)
                is ParseResult.Other -> inspectOther(input, parsed)
                else -> UrlInspection(input, null, null, false, null, emptyList(), null, null, null, emptyList(), null)
            }
        } catch (e: RuntimeException) {
            incomplete(input, found)
        } catch (e: StackOverflowError) {
            incomplete(input, found)
        }
    }

    private fun incomplete(
        input: String,
        url: ParsedHttpUrl?,
    ): UrlInspection =
        UrlInspection(
            input = input,
            url = url?.toUrlString(),
            matchedText = url?.raw,
            assumedScheme = url?.assumedScheme ?: false,
            cleanedUrl = null,
            removedParams = emptyList(),
            unwrappedFrom = null,
            registrableDomain = url?.registrableDomain,
            unicodeHost = url?.unicodeHost,
            findings = listOf(Finding(FindingKind.CHECK_INCOMPLETE, Severity.CAUTION, "the check stopped early")),
            verdict = Verdict.CAUTION,
        )

    private fun inspectWeb(
        input: String,
        original: ParsedHttpUrl,
        keep: Set<String>,
    ): UrlInspection {
        val cleaned = cleaner.clean(original, keep)
        val destination = (UrlParser.parse(cleaned.url) as? ParseResult.Http)?.url ?: original
        val findings =
            (analyzers.flatMap { it.analyze(destination) } + characterFindings(original, destination, cleaned))
                .distinct()
                .sortedByDescending { it.severity }
        return UrlInspection(
            input = input,
            url = original.toUrlString(),
            matchedText = original.raw,
            assumedScheme = original.assumedScheme,
            cleanedUrl = cleaned.url,
            removedParams = cleaned.removed,
            unwrappedFrom = cleaned.unwrappedFrom,
            registrableDomain = destination.registrableDomain,
            unicodeHost = destination.unicodeHost,
            findings = findings,
            verdict =
                VerdictScorer.score(
                    findings,
                    isHttps = destination.scheme == "https",
                    destinationHidden = findings.any { it.kind == FindingKind.KNOWN_SHORTENER },
                ),
        )
    }

    /**
     * Hidden characters only survive in the original text (the cleaned link is canonical), and an
     * unwrapped destination can hide encoding tricks of its own. One finding per kind, the original's first.
     */
    private fun characterFindings(
        original: ParsedHttpUrl,
        destination: ParsedHttpUrl,
        cleaned: CleanResult,
    ): List<Finding> {
        val unwrapped = if (cleaned.unwrappedFrom != null) CharacterAnalyzer.analyze(destination) else emptyList()
        val unreadable =
            cleaned.unreadableRedirect?.let {
                Finding(FindingKind.UNREADABLE_REDIRECT, Severity.CAUTION, it.take(MAX_EVIDENCE_CHARS))
            }
        return (CharacterAnalyzer.analyze(original) + unwrapped).distinctBy { it.kind } + listOfNotNull(unreadable)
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
            matchedText = other.raw,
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
        const val MAX_EVIDENCE_CHARS = 200
        val DANGEROUS_SCHEMES = setOf("javascript", "vbscript", "data", "file", "intent", "content", "blob")
    }
}
