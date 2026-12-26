package io.github.upperpanda1.urltoolbox.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.payload.PayloadWriter
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The link engine and the parsers on Android's own Java library, back to API 26. Their other tests run on a JDK,
 * which has methods Android got later, another regular-expression engine and other Unicode tables: until 2026-12-26
 * a link with an encoded tracking part stopped the app on Android 8 to 12, and every test passed.
 */
@RunWith(AndroidJUnit4::class)
class LinkEngineDeviceTest {
    private val engine = UrlEngineFactory.create()

    @Test
    fun encodedParts_areCleanedAndUnwrapped() {
        val tracked = engine.inspectOffline("https://www.example.co.uk/a?id=1&utm_campaign=spring%20sale%20%E2%9C%93")
        assertEquals("https://www.example.co.uk/a?id=1", tracked.cleanedUrl)
        assertEquals("spring sale ✓", tracked.removedParams.single().value)
        // From OkHttp's Public Suffix List, which is an asset on Android and a resource on a JDK.
        assertEquals("example.co.uk", tracked.registrableDomain)

        val wrapped = engine.inspectOffline("https://www.google.com/url?q=https%3A%2F%2Fexample.org%2Fa%3Fb%3D1&sa=D")
        assertEquals("https://example.org/a?b=1", wrapped.cleanedUrl)
    }

    @Test
    fun lookalikes_areFound() {
        fun kinds(link: String) = engine.inspectOffline(link).findings.map { it.kind }
        assertTrue(FindingKind.CONFUSABLE_LOOKALIKE in kinds("https://p\u0430ypal.com/"))
        assertTrue(FindingKind.CONFUSABLE_LOOKALIKE in kinds("https://paypa1.com/"))
        assertTrue(FindingKind.BRAND_IN_SUBDOMAIN in kinds("https://paypal.com.account-check.top/"))
        assertTrue(FindingKind.INVISIBLE_OR_BIDI_CHARS in kinds("https://ex\u200Bample.org/"))
    }

    @Test
    fun codeContents_areReadBackAsWritten() {
        listOf(
            Payload.Wifi("Café; \"Pixel\"", "pass:wörd", WifiSecurity.WPA, hidden = false),
            Payload.Email(listOf("ana@example.org"), subject = "Grüße & more", body = "Line 1\nLine 2 😀"),
        ).forEach { assertEquals(it, PayloadParser.parse(PayloadWriter.write(it))) }
    }
}
