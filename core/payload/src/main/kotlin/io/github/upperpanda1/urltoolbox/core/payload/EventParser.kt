package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** The first VEVENT of an iCalendar text, bare or inside VCALENDAR (RFC 5545). */
internal object EventParser {
    fun parse(text: String): Payload.Event? {
        val event = vevent(ContentLines.read(text))

        fun first(name: String) = event.firstOrNull { it.name == name }
        val summary = first("SUMMARY")?.text().orNull()
        val start = first("DTSTART")?.let { time(it) }
        val found =
            Payload.Event(
                summary = summary,
                start = start,
                end = first("DTEND")?.let { time(it) },
                location = first("LOCATION")?.text().orNull(),
                description = first("DESCRIPTION")?.text().orNull(),
            )
        return found.takeIf { summary != null || start != null }
    }

    /**
     * The lines between the first `BEGIN:VEVENT` and its `END:VEVENT`; empty when there's none. What stands inside
     * another part of the event, such as an alarm, has a text of its own and is left out.
     */
    private fun vevent(lines: List<ContentLines.Line>): List<ContentLines.Line> {
        fun isMarker(
            line: ContentLines.Line,
            name: String,
        ) = line.name == name && line.raw.trim().equals("VEVENT", ignoreCase = true)
        val begin = lines.indexOfFirst { isMarker(it, "BEGIN") }
        if (begin < 0) return emptyList()
        var inside = 0
        return lines.drop(begin + 1).takeWhile { !isMarker(it, "END") }.filter { line ->
            if (line.name == "BEGIN") inside++
            val own = inside == 0
            if (line.name == "END" && inside > 0) inside--
            own
        }
    }

    /** DATE (`YYYYMMDD`) or DATE-TIME (`YYYYMMDDTHHMMSS`, `…Z`, or with `TZID`), RFC 5545 §3.3.4–3.3.5. */
    private fun time(line: ContentLines.Line): EventTime? {
        val value = line.raw.trim()
        val utc = value.endsWith("Z") || value.endsWith("z")
        val tzid = line.param("TZID")?.trim()?.takeIf { it.isNotEmpty() }
        return try {
            when (value.length) {
                DATE_LENGTH -> EventTime.Day(LocalDate.parse(value, DATE))
                DATE_TIME_LENGTH, DATE_TIME_LENGTH + 1 -> {
                    val local = LocalDateTime.parse(value.removeSuffix("Z").removeSuffix("z").uppercase(), DATE_TIME)
                    when {
                        utc -> EventTime.Utc(local)
                        tzid != null -> EventTime.InZone(local, tzid)
                        else -> EventTime.Floating(local)
                    }
                }
                else -> null
            }
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** Strict, so 2025-02-30 or 25:00 is rejected instead of rolled over. */
    private val DATE: DateTimeFormatter =
        DateTimeFormatter
            .ofPattern(
                "uuuuMMdd",
            ).withResolverStyle(ResolverStyle.STRICT)
    private val DATE_TIME: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss").withResolverStyle(ResolverStyle.STRICT)
    private val DATE_LENGTH = "yyyyMMdd".length
    private val DATE_TIME_LENGTH = "yyyyMMddTHHmmss".length
}
