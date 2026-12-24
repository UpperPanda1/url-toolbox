package io.github.upperpanda1.urltoolbox.core.payload

import java.time.format.DateTimeFormatter

/**
 * vCard 3.0 and VEVENT writing for [PayloadWriter]: content lines in CRLF, TEXT escaping. Phone numbers and links are
 * escaped, too: RFC 6350 §3.4 asks for it in every value, and other readers take it off again (`OtherReadersTest`).
 */
internal object CardWriter {
    fun vcard(c: Payload.Contact): String =
        lines {
            line("BEGIN:VCARD")
            line("VERSION:3.0")
            // N and FN are both required in 3.0 (RFC 2426 §3.1), also when they are empty.
            line("N:" + text(c.familyName.orEmpty()) + ";" + text(c.givenName.orEmpty()) + ";;;")
            line("FN:" + text(c.name.orEmpty()))
            c.organization?.let { line("ORG:" + text(it)) }
            c.title?.let { line("TITLE:" + text(it)) }
            c.phones.forEach { line("TEL:" + text(it)) }
            c.emails.forEach { line("EMAIL:" + text(it)) }
            c.urls.forEach { line("URL:" + text(it)) }
            c.address?.let { line("ADR:;;" + text(it) + ";;;;") }
            c.note?.let { line("NOTE:" + text(it)) }
            line("END:VCARD")
        }

    fun vevent(e: Payload.Event): String =
        lines {
            line("BEGIN:VEVENT")
            e.summary?.let { line("SUMMARY:" + text(it)) }
            e.start?.let { line(time("DTSTART", it)) }
            e.end?.let { line(time("DTEND", it)) }
            e.location?.let { line("LOCATION:" + text(it)) }
            e.description?.let { line("DESCRIPTION:" + text(it)) }
            line("END:VEVENT")
        }

    private fun time(
        name: String,
        t: EventTime,
    ): String =
        when (t) {
            is EventTime.Day -> "$name;VALUE=DATE:" + t.date.format(DATE)
            is EventTime.Floating -> "$name:" + t.dateTime.format(DATE_TIME)
            is EventTime.Utc -> "$name:" + t.dateTime.format(DATE_TIME) + "Z"
            is EventTime.InZone -> "$name;TZID=${t.zoneId}:" + t.dateTime.format(DATE_TIME)
        }

    /** TEXT escaping (RFC 5545 §3.3.11, RFC 6350 §3.4); every line break is written as `\n`. */
    private fun text(value: String): String =
        buildString {
            for (c in PayloadWriter.normalizeLines(value)) {
                when (c) {
                    '\\', ';', ',' -> append('\\').append(c)
                    '\n' -> append("\\n")
                    else -> append(c)
                }
            }
        }

    private class Lines {
        val out = StringBuilder()

        fun line(text: String) {
            out.append(text).append("\r\n")
        }
    }

    /** Content lines end in CRLF (RFC 5545 §3.1, RFC 6350 §3.2). */
    private fun lines(block: Lines.() -> Unit): String = Lines().apply(block).out.toString()

    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuuMMdd")
    private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss")
}
