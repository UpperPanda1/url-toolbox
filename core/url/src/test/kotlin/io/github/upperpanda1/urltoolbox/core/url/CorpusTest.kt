package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import org.junit.Test

/** Runs the engine over the corpora in :core:testing (url-safety-engine.md §7). */
class CorpusTest {
    private val inspector = UrlEngineFactory.create()

    private fun rows(name: String): List<List<String>> =
        checkNotNull(javaClass.getResourceAsStream("/fixtures/corpus/$name")) { "$name missing" }
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line -> line.split('\t').map(::unescape) }

    /** The TSV writes invisible characters as `\uXXXX` and a backslash as `\\`. */
    private fun unescape(text: String): String =
        Regex("""\\u([0-9A-Fa-f]{4})|\\\\""").replace(text) { m ->
            m.groupValues[1]
                .takeIf { it.isNotEmpty() }
                ?.toInt(16)
                ?.toChar()
                ?.toString() ?: "\\"
        }

    @Test
    fun corpus_phishingLike_allCautionOrDangerWithExpectedKinds() = expectWarnings("phishing_like.tsv", atLeast = 60)

    /** Real links from a public phishing feed (roadmap M1b exit): text only, never opened. */
    @Test
    fun corpus_publicPhishing_allCautionOrDangerWithExpectedKinds() =
        expectWarnings("phishing_public.tsv", atLeast = 20)

    /** Every row is caution or danger and has at least the warnings its second column names. */
    private fun expectWarnings(
        name: String,
        atLeast: Int,
    ) {
        val rows = rows(name)
        rows.size shouldBeGreaterThanOrEqual atLeast
        val misses =
            rows.mapNotNull { (url, kinds) ->
                val result = inspector.inspectOffline(url)
                val expected = kinds.split(',').map { FindingKind.valueOf(it.trim()) }
                val found = result.findings.map { it.kind }
                val verdictOk = result.verdict == Verdict.CAUTION || result.verdict == Verdict.DANGER
                if (verdictOk &&
                    found.containsAll(expected)
                ) {
                    null
                } else {
                    "$url: ${result.verdict} $found, expected $expected"
                }
            }
        misses.shouldBeEmpty()
    }

    @Test
    fun corpus_benign_noDangerAndFewDocumentedCautions() {
        val rows = rows("benign.tsv")
        rows.size shouldBeGreaterThanOrEqual 60
        val problems = mutableListOf<String>()
        var cautions = 0
        for (row in rows) {
            val url = row[0]
            val reason = row.getOrNull(1).orEmpty()
            val result = inspector.inspectOffline(url)
            when (result.verdict) {
                Verdict.LOOKS_OKAY -> if (reason.isNotEmpty()) problems += "$url: looks okay, expected: $reason"
                Verdict.UNKNOWN ->
                    if (reason != SHORT_LINK) problems += "$url: hides its destination, ${result.findings}"
                Verdict.CAUTION -> {
                    cautions++
                    if (reason.isEmpty()) problems += "$url: undocumented caution ${result.findings}"
                }
                else -> problems += "$url: ${result.verdict} ${result.findings}"
            }
        }
        problems.shouldBeEmpty()
        (cautions.toDouble() / rows.size) shouldBeLessThanOrEqual 0.05
    }

    private companion object {
        /** The reason column of an honest link whose verdict is UNKNOWN. */
        const val SHORT_LINK = "short link"
    }
}
