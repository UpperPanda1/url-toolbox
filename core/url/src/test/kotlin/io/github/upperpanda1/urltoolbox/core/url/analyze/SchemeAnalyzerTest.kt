package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import org.junit.Test

class SchemeAnalyzerTest {
    @Test
    fun plainHttp_isCaution() =
        SchemeAnalyzer.check(
            FindingKind.PLAIN_HTTP,
            Severity.CAUTION,
            positives =
                listOf(
                    "http://ex.com",
                    "HTTP://EX.COM/",
                    "http://192.168.1.1/",
                    "http://ex.com:443/",
                    "http://www.bank.co.uk/login",
                    "http://a.b.c.example.org/?q=1",
                    "http://[::1]/",
                    "http://ex.com#f",
                ),
            negatives = listOf("https://ex.com", "ex.com", "www.example.org/path", "HTTPS://EX.COM"),
        )
}
