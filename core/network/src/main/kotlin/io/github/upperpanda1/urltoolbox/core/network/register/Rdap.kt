package io.github.upperpanda1.urltoolbox.core.network.register

import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.model.SiteRegister
import io.github.upperpanda1.urltoolbox.core.network.jsonObject
import io.github.upperpanda1.urltoolbox.core.network.outcomeOf
import io.github.upperpanda1.urltoolbox.core.network.shorten.ServiceHttpClient
import io.github.upperpanda1.urltoolbox.core.network.startOf
import io.github.upperpanda1.urltoolbox.core.network.text
import io.github.upperpanda1.urltoolbox.core.url.Registers
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Clock
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Asks the register of a site's ending by RDAP (RFC 9082, 9083), the open interface every register of a generic ending
 * has to offer. Only the site's name leaves the phone, and only to that register: none of them redirects, and a
 * redirect isn't followed (M7c plan, F3 to F8).
 *
 * @param client gives one from [ServiceHttpClient]; it is made with the first question.
 * @param zone whose calendar days are counted by.
 */
class Rdap(
    client: () -> OkHttpClient,
    private val registers: Registers,
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : SiteRegister {
    private val client by lazy(client)

    override suspend fun hostFor(site: String): String? = questionAbout(site)?.host

    override suspend fun ask(site: String): AgeAnswer {
        val question = questionAbout(site) ?: return AgeAnswer.NotFound
        val request =
            Request
                .Builder()
                .url(question)
                .header("Accept", "application/rdap+json")
                .header("User-Agent", ServiceHttpClient.USER_AGENT)
                .build()
        return client.outcomeOf(
            request,
            notTheirs = AgeAnswer.ServiceDown,
            unreachable = AgeAnswer::Unreachable,
        ) { response ->
            when (response.code) {
                OK -> jsonObject(response.startOf(MAX_BODY_BYTES))?.takeIf { it.isASite() }?.let(::age)
                // Or no name that this register gives out, such as a page on a shared address.
                NOT_FOUND, BAD_REQUEST -> AgeAnswer.NotFound
                FORBIDDEN, TOO_MANY_REQUESTS -> AgeAnswer.Refused
                else -> null
            } ?: AgeAnswer.ServiceDown
        }
    }

    private fun questionAbout(site: String): HttpUrl? =
        registers
            .addressFor(site)
            ?.toHttpUrl()
            ?.newBuilder()
            ?.addPathSegment("domain")
            ?.addPathSegment(site)
            ?.build()

    private fun JsonObject.isASite() = this["objectClassName"].text() == "domain"

    /** A site that was let go and registered again counts from then: what was there before was somebody else's. */
    private fun age(site: JsonObject): AgeAnswer {
        val today = clock.instant().atZone(zone()).toLocalDate()
        val on =
            (site["events"] as? JsonArray)
                .orEmpty()
                .mapNotNull { it as? JsonObject }
                .filter { it["eventAction"].text() in BEGINNINGS }
                .mapNotNull { it["eventDate"].text()?.let(::dayOf) }
                .maxOrNull()
                // A phone's clock may be a little slow. Further ahead, the date is wrong.
                ?.takeIf { it in EARLIEST..today.plusDays(1) }
                ?: return AgeAnswer.NoDate
        return AgeAnswer.Registered(on, ChronoUnit.DAYS.between(on, today).coerceAtLeast(0))
    }

    /** RFC 3339 is what they should write. Some leave the offset out, and a date alone costs nothing to read. */
    private fun dayOf(text: String): LocalDate? =
        try {
            when (val read = written.parseBest(text, OffsetDateTime::from, LocalDateTime::from, LocalDate::from)) {
                is OffsetDateTime -> read.atZoneSameInstant(zone()).toLocalDate()
                is LocalDateTime -> read.toLocalDate()
                else -> read as LocalDate
            }
        } catch (_: DateTimeException) {
            null
        }

    private companion object {
        val BEGINNINGS = setOf("registration", "reregistration")
        val written: DateTimeFormatter =
            DateTimeFormatterBuilder()
                .append(DateTimeFormatter.ISO_LOCAL_DATE)
                .optionalStart()
                .appendLiteral('T')
                .append(DateTimeFormatter.ISO_LOCAL_TIME)
                .optionalStart()
                .appendOffsetId()
                .toFormatter(Locale.ROOT)

        /** The first names were given out in 1985. */
        val EARLIEST: LocalDate = LocalDate.of(1985, 1, 1)

        /** The longest answer of 191 was 17 KB. */
        const val MAX_BODY_BYTES = 262_144L
        const val OK = 200
        const val BAD_REQUEST = 400
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val TOO_MANY_REQUESTS = 429
    }
}
