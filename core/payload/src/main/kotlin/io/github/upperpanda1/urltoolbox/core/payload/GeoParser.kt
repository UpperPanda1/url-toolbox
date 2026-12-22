package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.Payload.Geo.Companion.MAX_LATITUDE
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Geo.Companion.MAX_LONGITUDE
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/**
 * `geo:lat,lon[,alt][;crs=…][;u=…]` (RFC 5870 §3.3) plus Android's `?q=label`. Numbers must be plain
 * decimals (`num = [ "-" ] 1*DIGIT [ "." 1*DIGIT ]`); latitude −90..90 and longitude −180..180, or the
 * code is invalid and stays text.
 */
internal object GeoParser {
    fun parse(rest: String): Payload.Geo? {
        val numbers =
            rest
                .substringBefore('?')
                .substringBefore(';')
                .split(',')
                .takeIf { it.size in MIN_COORDINATES..MAX_COORDINATES }
                ?.map { number(it.trim()) }
                ?.takeIf { n -> n.all { it != null } }
                ?.filterNotNull()
                ?.takeIf { (lat, lon) -> lat in -MAX_LATITUDE..MAX_LATITUDE && lon in -MAX_LONGITUDE..MAX_LONGITUDE }
        return numbers?.let { Payload.Geo(it[0], it[1], it.getOrNull(2), label(rest)) }
    }

    private fun label(rest: String): String? {
        val query = if ('?' in rest) rest.substringAfter('?') else ""
        return query
            .split('&')
            .firstOrNull { it.substringBefore('=').equals("q", ignoreCase = true) && '=' in it }
            ?.substringAfter('=')
            ?.let { Percent.decode(it, plusIsSpace = true) }
            .orNull()
    }

    /** A plain decimal that fits a double; `-0` becomes `0` so equal places compare equal. */
    private fun number(text: String): Double? {
        val digits = text.removePrefix("-")
        val parts = digits.split('.')
        val plain = parts.size in 1..2 && parts.all { p -> p.isNotEmpty() && p.all { it in '0'..'9' } }
        return if (plain) (text.toDouble() + 0.0).takeIf { it.isFinite() } else null
    }

    private const val MIN_COORDINATES = 2
    private const val MAX_COORDINATES = 3
}
