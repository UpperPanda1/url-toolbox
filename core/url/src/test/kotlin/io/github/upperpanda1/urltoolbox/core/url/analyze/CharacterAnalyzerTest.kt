package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.kotest.matchers.string.shouldContain
import org.junit.Test

class CharacterAnalyzerTest {
    @Test
    fun invisibleOrBidi_isDanger() =
        CharacterAnalyzer.check(
            FindingKind.INVISIBLE_OR_BIDI_CHARS,
            Severity.DANGER,
            positives =
                listOf(
                    "https://pay\u200Bpal.com/",
                    "https://ex.com/\u202Efdp.exe",
                    "https://ex.com/\u2066x\u2069",
                    "https://\uFEFFex.com/",
                    "https://ex.com/?a=\u200D",
                    "https://ex\u200C.com/",
                    "https://ex.com/\u200E",
                    "https://ex.com/\u202A",
                    "https://ex.com/\u00ADa",
                    "https://ex.com/\u2060",
                    "https://ex.com/\u3164",
                    "https://ex.com/\u061C",
                    "https://ex.com/a\u200Db",
                    "https://\u09B0\u200D\u09CD\u09AF.com/",
                ),
            negatives =
                listOf(
                    "https://ex.com/",
                    "https://пример.рф/",
                    "https://ex.com/a%E2%80%8B",
                    "https://ex.com/ü",
                    // Bengali and Persian spelling needs joiners; emoji links have selectors and joiners.
                    "https://bn.wikipedia.org/wiki/\u09B0\u200D\u09CD\u09AF",
                    "https://fa.wikipedia.org/wiki/\u0645\u06CC\u200C\u062E",
                    "https://ex.com/\u2764\uFE0F",
                ),
        )

    @Test
    fun invisible_evidenceNamesTheCharacter() {
        CharacterAnalyzer
            .findingsFor("https://pay\u200Bpal.com/")
            .single { it.kind == FindingKind.INVISIBLE_OR_BIDI_CHARS }
            .evidence shouldContain "U+200B"
    }

    @Test
    fun encodedHostOrPathTricks_isCaution() =
        CharacterAnalyzer.check(
            FindingKind.ENCODED_HOST_OR_PATH_TRICKS,
            Severity.CAUTION,
            positives =
                listOf(
                    "https://ex%2Ecom/",
                    "https://evil.com%2F@paypal.com/",
                    "https://ex.com/a%252Fb",
                    "https://ex.com/%255C..",
                    "https://evil.com\\@paypal.com/",
                    "https://%65x.com/",
                    "https://ex.com/%252e%252e/",
                ),
            negatives =
                listOf(
                    "https://ex.com/a%2Fb",
                    "https://ex.com/?q=100%25",
                    "https://ex.com/a%20b",
                    "https://ex.com/",
                    // A link inside a link inside a parameter is written like this: sign-in pages are full of them.
                    "https://ex.com/login?continue=https%3A%2F%2Fex.com%2Fgo%3Fto%3Dhttps%253A%252F%252Fex.org%252F",
                    "https://ex.com/app#next=%252Fhome",
                ),
        )

    @Test
    fun veryLongUrl_isInfo() =
        CharacterAnalyzer.check(
            FindingKind.VERY_LONG_URL,
            Severity.INFO,
            positives = (1..8).map { "https://ex.com/" + "a".repeat(190 + it * 10) },
            negatives = listOf("https://ex.com/", "https://ex.com/" + "a".repeat(150), "https://ex.com/?q=1", "ex.com"),
        )
}
