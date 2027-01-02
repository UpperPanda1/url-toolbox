package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull
import java.time.LocalDate
import java.time.Year
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * One flight of a boarding pass.
 *
 * @property flight airline and number, "AC 834".
 * @property day of the year, because the pass doesn't say which year ([nearestDay]).
 */
data class FlightLeg(
    val flight: String,
    val from: String,
    val to: String,
    val day: Int?,
    val seat: String?,
)

/**
 * IATA's bar coded boarding pass (Resolution 792): fields of fixed width, 23 characters for the passenger and 37 for
 * each flight, whose last two say how much follows that only airlines read.
 */
internal object BoardingPassParser {
    private const val HEAD = 23
    private const val LEG = 37
    private const val HEX = 16
    private val head = Regex("M([1-4])([A-Z][A-Z/ .'-]{19})[A-Z ]")
    private val leg =
        Regex(
            "[A-Z0-9 ]{7}([A-Z]{3})([A-Z]{3})([A-Z0-9 ]{3})([0-9 ]{4}[0-9A-Z ])(\\d{3}| {3})[A-Z ]([A-Z0-9 ]{4})" +
                "[A-Z0-9 ]{5}[A-Z0-9 ]([0-9A-F]{2})",
        )

    fun parse(text: String): Payload.BoardingPass? {
        val (count, name) = head.matchEntire(text.take(HEAD))?.destructured ?: return null
        val legs =
            generateSequence(part(text.drop(HEAD))) { part(it.after) }
                .take(count.toInt())
                .mapNotNull { flight(it.fields) }
                .toList()
        return if (legs.size < count.toInt()) null else Payload.BoardingPass(readable(name), legs)
    }

    /** The [fields] of one flight, and what comes [after] it and what only airlines read. */
    private class Part(
        val fields: List<String>,
        val after: String,
    )

    private fun part(text: String): Part? =
        leg.matchEntire(text.take(LEG))?.groupValues?.let { Part(it, text.drop(LEG + it.last().toInt(HEX))) }

    @Suppress("MagicNumber") // Positions in the pattern above.
    private fun flight(fields: List<String>): FlightLeg? {
        val day = fields[5].orNull()?.toInt()
        if (day != null && day !in 1..LONGEST_YEAR) return null
        return FlightLeg(
            "${fields[3].trim()} ${fields[4].trim().trimStart('0')}",
            fields[1],
            fields[2],
            day,
            fields[6].trim().trimStart('0').orNull(),
        )
    }

    /** "DESMARAIS/LUC" is how airlines write it. */
    private fun readable(name: String) =
        listOf(name.substringAfter('/', ""), name.substringBefore('/')).mapNotNull { it.orNull() }.joinToString(" ")
}

/** The [dayOfYear]th day that lies nearest to [now], or null when none of the years around it has as many. */
fun nearestDay(
    dayOfYear: Int,
    now: LocalDate,
): LocalDate? =
    (now.year - 1..now.year + 1)
        .filter { dayOfYear in 1..Year.of(it).length() }
        .map { LocalDate.ofYearDay(it, dayOfYear) }
        .minByOrNull { abs(ChronoUnit.DAYS.between(it, now)) }

private const val LONGEST_YEAR = 366
