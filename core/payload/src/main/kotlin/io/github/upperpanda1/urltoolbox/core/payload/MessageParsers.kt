package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.MAX_LIST
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/** Email (`mailto:` RFC 6068, MATMSG), phone (`tel:`) and text messages (`sms:` RFC 5724, `SMSTO:`). */
internal object MessageParsers {
    fun parseMailto(rest: String): Payload.Email? {
        val path = rest.substringBefore('?')
        val query = if ('?' in rest) rest.substringAfter('?') else ""
        val to = addresses(path).toMutableList()
        val cc = mutableListOf<String>()
        val bcc = mutableListOf<String>()
        var subject: String? = null
        var body: String? = null
        for ((name, value) in fields(query)) {
            when (name) {
                "to" -> to += addresses(value)
                "cc" -> cc += addresses(value)
                "bcc" -> bcc += addresses(value)
                "subject" -> subject = subject ?: Percent.decode(value).orNull()
                "body" -> body = body ?: lines(Percent.decode(value)).takeIf { it.isNotEmpty() }
            }
        }
        val email = Payload.Email(to.take(MAX_LIST), cc.take(MAX_LIST), bcc.take(MAX_LIST), subject, body)
        val hasAddress = listOf(email.to, email.cc, email.bcc).any { it.isNotEmpty() }
        return email.takeIf { hasAddress || subject != null || body != null }
    }

    fun parseMatmsg(rest: String): Payload.Email? {
        val f = KeyedFields.read(rest)
        val to = f.all("TO").mapNotNull { it.value.orNull() }.take(MAX_LIST)
        val subject = f.first("SUB").orNull()
        val body = f.first("BODY")?.let { lines(it) }?.takeIf { it.isNotEmpty() }
        if (to.isEmpty() && subject == null && body == null) return null
        return Payload.Email(to = to, subject = subject, body = body)
    }

    fun parseTel(rest: String): Payload.Phone? = Percent.decode(rest).orNull()?.let { Payload.Phone(it) }

    /** `sms:n1,n2?body=…` (RFC 5724), and the legacy `sms:number:body`. */
    fun parseSmsUri(rest: String): Payload.Sms? {
        val hasQuery = '?' in rest
        var path = rest.substringBefore('?')
        var body = if (hasQuery) fields(rest.substringAfter('?')).firstOrNull { it.first == "body" }?.second else null
        if (!hasQuery && ':' in path) {
            body = path.substringAfter(':')
            path = path.substringBefore(':')
        }
        val numbers = path.split(',').mapNotNull { Percent.decode(it).orNull() }.take(MAX_LIST)
        if (numbers.isEmpty()) return null
        return Payload.Sms(numbers, body?.let { lines(Percent.decode(it)) }?.takeIf { it.isNotEmpty() })
    }

    /** `SMSTO:number:message`, with the message as written (not percent-encoded). */
    fun parseSmsto(rest: String): Payload.Sms? {
        val number = rest.substringBefore(':').orNull() ?: return null
        val body = if (':' in rest) lines(rest.substringAfter(':')).takeIf { it.isNotEmpty() } else null
        return Payload.Sms(listOf(number), body)
    }

    private fun addresses(value: String): List<String> = value.split(',').mapNotNull { Percent.decode(it).orNull() }

    /** `name=value` pairs joined by `&`; names lower-cased (RFC 6068: case-insensitive). */
    private fun fields(query: String): List<Pair<String, String>> =
        query
            .split('&')
            .filter { '=' in it }
            .take(MAX_FIELDS)
            .map { Percent.decode(it.substringBefore('=')).lowercase() to it.substringAfter('=') }

    /** Line breaks become `\n`, so a body reads the same whichever way the code wrote them. */
    private fun lines(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n')

    private const val MAX_FIELDS = 32
}
