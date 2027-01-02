package io.github.upperpanda1.urltoolbox.core.ui.result

import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/**
 * An event's time in the reader's own words and zone. A time in another zone is converted, so "20:00 in Tokyo"
 * reads as when it happens here; one in a zone this phone doesn't know keeps its clock time and names the zone.
 */
fun EventTime.asText(
    here: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val both = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    return when (this) {
        is EventTime.Day -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        is EventTime.Floating -> dateTime.format(both)
        is EventTime.Utc -> dateTime.at(ZoneOffset.UTC, here).format(both)
        is EventTime.InZone ->
            zoneOrNull(zoneId)?.let { dateTime.at(it, here).format(both) } ?: "${dateTime.format(both)} ($zoneId)"
    }
}

/** "November 22", in the order the language has it, for a day whose year isn't known for certain. */
fun LocalDate.dayAndMonth(locale: Locale = Locale.getDefault()): String {
    val whole =
        DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.LONG, null, IsoChronology.INSTANCE, locale)
    return format(DateTimeFormatter.ofPattern(AROUND_THE_YEAR.replace(whole, "").trim(), locale))
}

/** The year with the signs and quoted words that join it to the rest: `, y`, ` 'de' y`, `y年`. */
private val AROUND_THE_YEAR = Regex("(?:'[^']*'|[\\s,])*y+(?:'[^']*'|[\\s,.\u5e74])*")

/** When it is, in epoch milliseconds, for a calendar app. All-day events are midnight UTC, as calendars expect. */
fun EventTime.toMillis(here: ZoneId = ZoneId.systemDefault()): Long =
    when (this) {
        is EventTime.Day -> date.atStartOfDay(ZoneOffset.UTC)
        is EventTime.Floating -> dateTime.atZone(here)
        is EventTime.Utc -> dateTime.atZone(ZoneOffset.UTC)
        is EventTime.InZone -> dateTime.atZone(zoneOrNull(zoneId) ?: here)
    }.toInstant().toEpochMilli()

private fun LocalDateTime.at(
    from: ZoneId,
    to: ZoneId,
): LocalDateTime = atZone(from).withZoneSameInstant(to).toLocalDateTime()

/** The name comes from the code, so it can be anything. */
private fun zoneOrNull(id: String): ZoneId? =
    try {
        ZoneId.of(id)
    } catch (_: DateTimeException) {
        null
    }
