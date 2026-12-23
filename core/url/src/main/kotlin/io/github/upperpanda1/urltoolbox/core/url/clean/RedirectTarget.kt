package io.github.upperpanda1.urltoolbox.core.url.clean

import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.UrlParser
import java.util.Base64

/** Reads the destination a redirect wrapper carries in one of its parameters. */
internal object RedirectTarget {
    /**
     * The web link a redirect target stands for. A redirector decodes a query value once, so the first
     * decode that gives a web link wins; decoding further could hide a trick the browser would see
     * (`paypal.com%2F@evil.com` is a link to evil.com). A target encoded twice is decoded again until it reads.
     * Bing writes the target in base64, and Google's AMP links leave out `https://`.
     */
    fun webLink(encoded: String): String? =
        decodings(encoded).firstNotNullOfOrNull { webLinkOrNull(it, schemeOptional = false) }
            ?: base64Decoded(encoded)?.let { webLinkOrNull(it, schemeOptional = false) }
            ?: webLinkOrNull(percentDecode(encoded), schemeOptional = true)

    /** A target that starts with a slash isn't a name without a scheme, so it never counts as one. */
    private fun webLinkOrNull(
        text: String,
        schemeOptional: Boolean,
    ): String? =
        (UrlParser.parse(text) as? ParseResult.Http)
            ?.url
            ?.takeIf { !it.assumedScheme || (schemeOptional && text.first() !in "/\\") }
            ?.toUrlString()

    private fun base64Decoded(text: String): String? =
        if (text.startsWith(BASE64_HTTP)) {
            runCatching { String(Base64.getUrlDecoder().decode(text), Charsets.UTF_8) }.getOrNull()
        } else {
            null
        }

    /** A target decoded as far as it goes, to show the reader what a wrapper points at. */
    fun fullyDecoded(encoded: String): String = decodings(encoded).last()

    /** The text after one decode, two, and so on, while decoding still changes it (at most five). */
    private fun decodings(encoded: String): Sequence<String> =
        generateSequence(percentDecode(encoded)) { previous ->
            percentDecode(previous).takeIf { it != previous }
        }.take(MAX_DECODE_PASSES)

    private const val MAX_DECODE_PASSES = 5

    /** What `http` looks like at the start of base64 text. */
    private const val BASE64_HTTP = "aHR0c"
}
