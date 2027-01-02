package io.github.upperpanda1.urltoolbox.core.payload

import java.math.BigDecimal

/**
 * Writes a [Payload] as code text, in the most widely read form (M2a plan, Decisions): Wi-Fi as
 * Android's own sharing writes it, contacts as vCard 3.0, email as `mailto:`, SMS as `sms:` with
 * `?body=` (RFC 5724), places as `geo:`, events as a bare VEVENT. [PayloadParser] reads every one back
 * to the same payload (the round-trip tests), with two normalisations: line breaks become `\n`, and an
 * open network's password is dropped.
 */
object PayloadWriter {
    fun write(payload: Payload): String =
        when (payload) {
            is Payload.Link -> payload.url
            is Payload.Text -> payload.text
            is Payload.Product -> payload.code
            is Payload.Wifi -> wifi(payload)
            is Payload.Contact -> CardWriter.vcard(payload)
            is Payload.Email -> mailto(payload)
            is Payload.Phone -> "tel:" + Percent.encode(payload.number, keep = PHONE_KEEP)
            is Payload.Sms -> sms(payload)
            is Payload.Geo -> geo(payload)
            is Payload.Event -> CardWriter.vevent(payload)
            // Only read, never made here: a code is made again from its own text.
            is Payload.LoginKey, is Payload.Esim, is Payload.Payment, is Payload.BoardingPass ->
                throw IllegalArgumentException("no form for ${payload.type}")
        }

    private fun wifi(w: Payload.Wifi): String {
        val type =
            when (w.security) {
                WifiSecurity.OPEN -> "nopass"
                WifiSecurity.WEP -> "WEP"
                WifiSecurity.WPA -> "WPA"
                WifiSecurity.WPA3 -> "SAE"
                WifiSecurity.ENTERPRISE -> "WPA2-EAP"
            }
        val password = w.password.takeIf { w.security != WifiSecurity.OPEN }
        return buildString {
            append("WIFI:S:")
                .append(keyed(w.ssid))
                .append(";T:")
                .append(type)
                .append(';')
            if (password != null) append("P:").append(keyed(password)).append(';')
            if (w.hidden) append("H:true;")
            append(';')
        }
    }

    /** ZXing's MECARD-style escaping: `\`, `;`, `,`, `:` and `"` get a backslash. */
    private fun keyed(value: String): String =
        buildString {
            for (c in value) {
                if (c in KEYED_SPECIALS) append('\\')
                append(c)
            }
        }

    private fun mailto(e: Payload.Email): String {
        val fields =
            listOfNotNull(
                e.cc.takeIf { it.isNotEmpty() }?.let { "cc=" + addresses(it) },
                e.bcc.takeIf { it.isNotEmpty() }?.let { "bcc=" + addresses(it) },
                e.subject?.let { "subject=" + Percent.encode(it) },
                e.body?.let { "body=" + Percent.encode(crlf(it)) },
            )
        return "mailto:" + addresses(e.to) + if (fields.isEmpty()) "" else fields.joinToString("&", prefix = "?")
    }

    private fun addresses(list: List<String>) = list.joinToString(",") { Percent.encode(it, keep = "@") }

    private fun sms(s: Payload.Sms): String {
        val numbers = s.numbers.joinToString(",") { Percent.encode(it, keep = PHONE_KEEP) }
        return "sms:" + numbers + (s.body?.let { "?body=" + Percent.encode(normalizeLines(it)) } ?: "")
    }

    private fun geo(g: Payload.Geo): String {
        val at = decimal(g.latitude) + "," + decimal(g.longitude) + (g.altitude?.let { "," + decimal(it) } ?: "")
        // A name that would be read as a place itself is written with the place in front.
        val query = g.label?.let { if (GeoParser.pin(it) == null) it else "$at($it)" }
        return "geo:" + at + (query?.let { "?q=" + Percent.encode(it) } ?: "")
    }

    /** A plain decimal, never `1.0E-5`: RFC 5870 numbers have no exponent. */
    private fun decimal(value: Double): String = BigDecimal.valueOf(value).toPlainString()

    /** RFC 6068 §5: line breaks in a body are `%0D%0A`. */
    private fun crlf(value: String) = normalizeLines(value).replace("\n", "\r\n")

    internal fun normalizeLines(value: String) = value.replace("\r\n", "\n").replace('\r', '\n')

    private const val KEYED_SPECIALS = "\\;,:\""

    /** Characters a phone number keeps besides digits and letters; `#` starts a URI fragment, so it is encoded. */
    private const val PHONE_KEEP = "+-.()*"
}
