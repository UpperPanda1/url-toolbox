package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.analyze.Analyzer
import io.github.upperpanda1.urltoolbox.core.url.analyze.CharacterAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.analyze.DeviceLogin
import io.github.upperpanda1.urltoolbox.core.url.clean.CleanResult
import io.github.upperpanda1.urltoolbox.core.url.clean.UrlCleaner

/**
 * The offline engine: finds the links in some text, cleans each, analyses the cleaned (and unwrapped)
 * link, and scores it. Never touches the network, and never throws: the text comes from QR codes and
 * other apps, so a failure inside a check gives a CAUTION result instead of a crash.
 */
class UrlInspector(
    private val cleaner: UrlCleaner,
    private val analyzers: List<Analyzer>,
) {
    /**
     * Inspects the first link in [input]; the result has no url when there is none. Parameters named in
     * [keep] are left in (the reader's "Put back").
     */
    fun inspectOffline(
        input: String,
        keep: Set<String> = emptySet(),
    ): UrlInspection = candidates(input).firstNotNullOfOrNull { inspect(input, it, keep) } ?: noLink(input)

    /**
     * Inspects every link in [input], the most worrying first, so a bad link after a good one is never
     * missed. Links that say `http(s)` come before bare names with the same verdict (`ok.so` may be a
     * missing space), then the order in the text decides. Empty when there is no link.
     */
    fun inspectAll(
        input: String,
        keep: Set<String> = emptySet(),
    ): List<UrlInspection> =
        candidates(input)
            .mapNotNull { inspect(input, it, keep) }
            .distinctBy { it.url }
            .sortedWith(compareByDescending<UrlInspection> { it.verdict }.thenBy { it.assumedScheme })

    /**
     * Inspects [url], which the caller knows to be one link (a redirect's target, a scanned link), so it is
     * never cut at a comma or quote the way a link in a sentence is. Parameters named in [keep] are left in.
     */
    fun inspectUrl(
        url: String,
        keep: Set<String> = emptySet(),
    ): UrlInspection = inspect(url, url, keep) ?: noLink(url)

    companion object {
        /** False when [input] is longer, or holds more links, than one check reads. */
        fun readsAllOf(input: String): Boolean =
            input.length <= MAX_INPUT_CHARS && UrlExtractor.extract(input).size < MAX_CANDIDATES

        private const val MAX_EVIDENCE_CHARS = 200
        private val DANGEROUS_SCHEMES = setOf("javascript", "vbscript", "data", "file", "intent", "content", "blob")
    }

    private fun candidates(input: String): List<String> = guarded({ UrlExtractor.extract(input) }, { emptyList() })

    /** Null when [candidate] turns out not to be a link. */
    private fun inspect(
        input: String,
        candidate: String,
        keep: Set<String>,
    ): UrlInspection? {
        var found: ParsedHttpUrl? = null
        return guarded({
            when (val parsed = UrlParser.parse(candidate)) {
                is ParseResult.Http -> inspectWeb(input, parsed.url.also { found = it }, keep)
                is ParseResult.Other -> inspectOther(input, parsed)
                ParseResult.Invalid -> null
            }
        }, { incomplete(input, candidate, found) })
    }

    /**
     * Third-party cleaning rules run on java.util.regex, which can overflow the stack on hostile input, so
     * StackOverflowError is caught along with any RuntimeException. The exception itself is dropped on
     * purpose: its message can hold the link, and release builds never log links.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private inline fun <T> guarded(
        block: () -> T,
        fallback: () -> T,
    ): T =
        try {
            block()
        } catch (e: RuntimeException) {
            fallback()
        } catch (e: StackOverflowError) {
            fallback()
        }

    private fun inspectWeb(
        input: String,
        original: ParsedHttpUrl,
        keep: Set<String>,
    ): UrlInspection {
        val unwrapped = cleaner.clean(original, keep)
        val cleaned =
            if (unwrapped.unwrappedFrom == null ||
                isGenuine(original)
            ) {
                unwrapped
            } else {
                cleaner.clean(original, keep, unwrap = false)
            }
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
     * Whether a redirect wrapper can be believed. The rules recognise wrappers by pattern (`google.` on any
     * ending), so an imitation such as `google.evil.example/url?q=https://www.paypal.com` would otherwise be
     * judged by the honest link it shows instead of by itself.
     */
    private fun isGenuine(wrapper: ParsedHttpUrl): Boolean =
        analyzers.none { analyzer ->
            analyzer.analyze(wrapper).any { it.relatedBrand != null || it.severity == Severity.DANGER }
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

    /** Non-web links: dangerous schemes are never opened; others (mailto:, WIFI:) are just information, but for logins. */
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
        val login = DeviceLogin.analyzeAppLink(other.raw)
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
            findings = login + finding,
            verdict =
                when {
                    dangerous -> Verdict.DANGER
                    login.isNotEmpty() -> Verdict.CAUTION
                    else -> Verdict.LOOKS_OKAY
                },
        )
    }
}

private fun noLink(input: String) =
    UrlInspection(input, null, null, false, null, emptyList(), null, null, null, emptyList(), null)

/** Always names a link, if only as written in [candidate]: a check that failed must still show what it was about. */
internal fun incomplete(
    input: String,
    candidate: String,
    url: ParsedHttpUrl?,
): UrlInspection =
    UrlInspection(
        input = input,
        url = url?.toUrlString() ?: candidate,
        matchedText = url?.raw ?: candidate,
        assumedScheme = url?.assumedScheme ?: false,
        cleanedUrl = null,
        removedParams = emptyList(),
        unwrappedFrom = null,
        registrableDomain = url?.registrableDomain,
        unicodeHost = url?.unicodeHost,
        findings = listOf(Finding(FindingKind.CHECK_INCOMPLETE, Severity.CAUTION, "the check stopped early")),
        verdict = Verdict.CAUTION,
    )
