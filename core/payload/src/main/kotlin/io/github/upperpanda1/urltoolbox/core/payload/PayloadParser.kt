package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat

/**
 * Reads a code's text into a [Payload] (M2a plan, Decisions). The first recognised form wins, in this
 * order: product code (by [BarcodeFormat], not by text), Wi-Fi, MECARD/BIZCARD, vCard, event, email,
 * phone, SMS, location, login key, eSIM, payment, package, boarding pass, link; anything else, and any typed code
 * too broken to read, is [Payload.Text],
 * so the person still sees what the code says. Never throws and never runs long: over [MAX_CHARS] the
 * text isn't parsed, and lists stop at [MAX_LIST].
 */
object PayloadParser {
    /** Longer text is returned as text, unparsed (the URL engine's limit, `MAX_INPUT_CHARS`). */
    const val MAX_CHARS = 8_192

    /** At most this many phones, emails, websites or recipients are kept. */
    const val MAX_LIST = 20

    /** A reader gets the trimmed text and the text after its prefix. */
    private class Reader(
        val prefix: String,
        val read: (whole: String, rest: String) -> Payload?,
    )

    private val readers: List<Reader> =
        listOf(
            Reader("WIFI:") { _, rest -> WifiParser.parse(rest) },
            Reader("MECARD:") { _, rest -> ContactParser.parseMecard(rest) },
            Reader("BIZCARD:") { _, rest -> ContactParser.parseBizcard(rest) },
            Reader("BEGIN:VCARD") { whole, _ -> ContactParser.parseVcard(whole) },
            Reader("BEGIN:VEVENT") { whole, _ -> EventParser.parse(whole) },
            Reader("BEGIN:VCALENDAR") { whole, _ -> EventParser.parse(whole) },
            Reader("MATMSG:") { _, rest -> MessageParsers.parseMatmsg(rest) },
            Reader("MAILTO:") { _, rest -> MessageParsers.parseMailto(rest) },
            Reader("TEL:") { _, rest -> MessageParsers.parseTel(rest) },
            Reader("SMSTO:") { _, rest -> MessageParsers.parseSmsto(rest) },
            Reader("MMSTO:") { _, rest -> MessageParsers.parseSmsto(rest) },
            Reader("SMS:") { _, rest -> MessageParsers.parseSmsUri(rest) },
            Reader("MMS:") { _, rest -> MessageParsers.parseSmsUri(rest) },
            Reader("GEO:") { _, rest -> GeoParser.parse(rest) },
            Reader("OTPAUTH://") { whole, _ -> SecretParsers.parseLoginKey(whole) },
            Reader("OTPAUTH-MIGRATION://") { whole, _ -> SecretParsers.parseExportedKeys(whole) },
            Reader("LPA:") { whole, rest -> SecretParsers.parseEsim(whole, rest) },
            Reader("BCD") { whole, _ -> EpcParser.parse(whole) },
            Reader("SPC") { whole, _ -> SwissBillParser.parse(whole) },
            Reader("UPI:") { whole, _ -> PaymentLinks.parseUpi(whole) },
            Reader("BITCOIN:") { whole, _ -> PaymentLinks.parseBitcoin(whole) },
            Reader("000201") { whole, _ -> EmvParser.parse(whole) },
            Reader("URLTO:") { _, rest -> rest.orNull()?.let { Payload.Link(it) } },
            Reader("MEBKM:") { _, rest ->
                KeyedFields
                    .read(rest)
                    .first("URL")
                    .orNull()
                    ?.let { Payload.Link(it) }
            },
        )

    /**
     * Third-party text can be anything, so a failure inside a reader gives text instead of a crash, as
     * `UrlInspector.inspectOffline` does. The exception is dropped on purpose: its message could hold
     * the code's content, and release builds never log content.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun parse(
        text: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ): Payload {
        if (text.length > MAX_CHARS) return Payload.Text(text)
        return try {
            parseUnguarded(text, format)
        } catch (e: RuntimeException) {
            Payload.Text(text)
        }
    }

    /** [parse] without the safety net, so tests can prove the readers themselves never throw. */
    internal fun parseUnguarded(
        text: String,
        format: BarcodeFormat,
    ): Payload = if (text.length > MAX_CHARS) Payload.Text(text) else read(text, format) ?: Payload.Text(text)

    private fun read(
        text: String,
        format: BarcodeFormat,
    ): Payload? {
        if (format.isProductCode) return ProductCodes.parse(text.trim(), format)
        val trimmed = text.trimStart()
        val reader = readers.firstOrNull { trimmed.startsWith(it.prefix, ignoreCase = true) }
        return if (reader ==
            null
        ) {
            withoutPrefix(text.trim(), format)
        } else {
            reader.read(trimmed, trimmed.substring(reader.prefix.length))
        }
    }

    /** Kinds that are known by their form and not by a word in front. */
    private fun withoutPrefix(
        text: String,
        format: BarcodeFormat,
    ): Payload? = Gs1.parse(text, format) ?: BoardingPassParser.parse(text) ?: link(text)

    /** A whole http(s) link with no spaces; text that only contains a link stays text. */
    private fun link(text: String): Payload? {
        val lower = text.lowercase()
        val isWeb = lower.startsWith("http://") || lower.startsWith("https://")
        return if (isWeb && text.none { it.isWhitespace() }) Payload.Link(text) else null
    }

    /** Null for blank, the trimmed value otherwise. */
    internal fun String?.orNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
