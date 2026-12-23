package io.github.upperpanda1.urltoolbox.core.network.shorten

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * A `Retry-After` header in seconds from [now]: it holds seconds or a date (RFC 9110 §10.2.3). At most a day, so a
 * strange answer can't lock a service away for longer; null when there is nothing to read.
 */
internal fun retryAfterSeconds(
    header: String?,
    now: Instant,
): Long? {
    val text = header?.trim().orEmpty()
    val seconds = text.takeIf { it.all(Char::isDigit) }?.toLongOrNull() ?: secondsUntil(text, now)
    return seconds?.coerceIn(0, MAX_WAIT_SECONDS)
}

private fun secondsUntil(
    date: String,
    now: Instant,
): Long? =
    try {
        Duration.between(now, ZonedDateTime.parse(date, DateTimeFormatter.RFC_1123_DATE_TIME)).seconds
    } catch (_: DateTimeParseException) {
        null
    }

private const val MAX_WAIT_SECONDS = 86_400L
