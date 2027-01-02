package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/**
 * Codes that are a secret themselves: the key behind somebody's login codes (`otpauth:`, Google Authenticator's key URI
 * format, and the export of several at once), and the code that fetches an eSIM (`LPA:`, GSMA SGP.22).
 */
internal object SecretParsers {
    /** @param whole `otpauth://totp/Example:alice?secret=…&issuer=Example`. */
    fun parseLoginKey(whole: String): Payload.LoginKey? {
        val fields = UriFields.of(whole)
        val secret = fields["secret"].orNull() ?: return null
        val label =
            Percent.decode(
                whole
                    .substringAfter(':')
                    .trimStart('/')
                    .substringBefore('?')
                    .substringAfter('/', ""),
            )
        val account = (if (':' in label) label.substringAfter(':') else label).orNull()
        // The name in front of the account is the older way to write it, and can't hold a colon.
        val issuer = fields["issuer"].orNull() ?: label.substringBefore(':', "").orNull()
        return Payload.LoginKey(issuer, account, secret, whole.trim())
    }

    fun parseExportedKeys(whole: String): Payload.LoginKey? =
        UriFields.of(whole)["data"].orNull()?.let { Payload.LoginKey(issuer = null, account = null, it, whole.trim()) }

    /** @param rest `1$rsp.example.com$code`, and behind another `$` what only the phone needs. */
    fun parseEsim(
        whole: String,
        rest: String,
    ): Payload.Esim? {
        val parts = rest.trim().split('$')
        if (parts.size < LEAST_PARTS || parts[0] != "1" || !isHost(parts[1])) return null
        return Payload.Esim(parts[1], parts[2].orNull(), whole.trim())
    }

    private const val LEAST_PARTS = 3
    private const val LONGEST_HOST = 253
    private val host = Regex("[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+")

    private fun isHost(text: String) = text.length <= LONGEST_HOST && host.matches(text)
}

/**
 * What follows the "?" of a URI, to its very end: names in lower case, both sides decoded. The first of two with one
 * name counts.
 */
internal object UriFields {
    fun of(uri: String): Map<String, String> = all(uri).reversed().toMap()

    /** Two apps can take a different one of two with the same name: what we show might not be what another pays. */
    fun hasOneTwice(uri: String): Boolean = all(uri).let { found -> found.distinctBy { it.first }.size < found.size }

    private fun all(uri: String): List<Pair<String, String>> =
        uri
            .substringAfter('?', "")
            .split('&')
            .filter { '=' in it }
            .map { Percent.decode(it.substringBefore('=')).lowercase() to valueOf(it) }

    private fun valueOf(field: String) = Percent.decode(field.substringAfter('='), plusIsSpace = true)
}

/**
 * Whether the text itself lets somebody else in. Such a code is never saved unasked, never offered to a web search and
 * never shown in a list. A Wi-Fi password is only a part of its code, and is hidden by itself.
 */
val Payload.isSecret: Boolean get() = this is Payload.LoginKey || this is Payload.Esim

/** What [text], read as this, says apart from any password or key, for looking through it. */
fun Payload.textWithoutSecret(text: String): String =
    when (this) {
        is Payload.Wifi -> WifiParser.withoutPassword(text)
        is Payload.LoginKey -> listOfNotNull(issuer, account).joinToString(" ")
        is Payload.Esim -> provider
        else -> text
    }
