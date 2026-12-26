package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Contact
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Email
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Event
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Geo
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Phone
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Sms
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Text
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Wifi
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.localDate
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * `parse(write(p)) == p` for generated payloads of every kind that has a writer, with every character
 * that needs escaping in some format (M2a plan, Task 3).
 */
class PayloadRoundTripTest {
    /** Letters, digits, spaces and every character some format escapes, plus non-ASCII. */
    private val alphabet = "abcXYZ019 \\;,:\"=?&%+#/@.-_'éü漢\n".toList()

    private fun raw(range: IntRange = 1..24) = Arb.list(Arb.element(alphabet), range).map { it.joinToString("") }

    /** A value the readers keep as written: no line breaks, no space at either end. */
    private fun word(range: IntRange = 1..24) =
        raw(range).map { it.replace('\n', ' ').trim() }.filter { it.isNotEmpty() }

    /** Free text: may hold line breaks, but no space at either end. */
    private val prose = raw(1..40).map { it.trim() }.filter { it.isNotEmpty() }

    /** Untrimmed, as Wi-Fi names and passwords may be. */
    private val secret = raw(1..24).map { it.replace('\n', ' ') }

    private val phone =
        Arb
            .list(Arb.element("0123456789+-() *#;,?".toList()), 1..16)
            .map {
                it.joinToString("").trim()
            }.filter { it.isNotEmpty() }
    private val email =
        Arb.bind(
            word(1..8),
            word(1..8),
        ) { a, b ->
            "${a.filter {
                it.isLetterOrDigit()
            }.ifEmpty { "a" }}@${b.filter { it.isLetterOrDigit() }.ifEmpty { "b" }}.example"
        }

    private fun <T> roundTrips(p: T) where T : Payload {
        val written = PayloadWriter.write(p)
        PayloadParser.parseUnguarded(written, BarcodeFormat.QR_CODE) shouldBe p
    }

    private fun check(
        iterations: Int = 1_000,
        arb: Arb<out Payload>,
    ) = runBlocking { checkAll(iterations, arb) { roundTrips(it) } }

    @Test
    fun wifi_roundTrips() {
        val wifi =
            Arb.bind(
                secret.filter { it.isNotEmpty() },
                secret.orNull(),
                Arb.enum<WifiSecurity>(),
                Arb.boolean(),
            ) { s, p, sec, h ->
                Wifi(s, if (sec == WifiSecurity.OPEN || p.isNullOrEmpty()) null else p, sec, h)
            }
        check(arb = wifi)
    }

    @Test
    fun contact_roundTrips() {
        val named =
            Arb.bind(word(), word().orNull(), word().orNull()) { name, family, given -> Triple(name, family, given) }
        val anonymous = Arb.constant(Triple<String?, String?, String?>(null, null, null))
        val contact =
            Arb
                .bind(
                    Arb.choice(named, anonymous),
                    word().orNull(),
                    word().orNull(),
                    Arb.list(phone, 0..3),
                    Arb.list(email, 0..3),
                    Arb.list(word(), 0..2),
                    word().orNull(),
                    prose.orNull(),
                ) { (name, family, given), org, title, phones, emails, urls, address, note ->
                    Contact(name, family, given, org, title, phones, emails, urls, address, note)
                }.filter { c ->
                    c.name != null ||
                        c.organization != null ||
                        c.phones.isNotEmpty() ||
                        c.emails.isNotEmpty() ||
                        c.urls.isNotEmpty() ||
                        c.address != null
                }
        check(arb = contact)
    }

    @Test
    fun email_roundTrips() {
        val mail =
            Arb.bind(
                Arb.list(email, 1..3),
                Arb.list(email, 0..2),
                Arb.list(email, 0..2),
                word().orNull(),
                raw(1..60).orNull(),
            ) { to, cc, bcc, subject, body ->
                Email(to, cc, bcc, subject, body)
            }
        check(arb = mail)
    }

    @Test
    fun phoneAndSms_roundTrip() {
        check(arb = phone.map { Phone(it) })
        check(arb = Arb.bind(Arb.list(phone, 1..3), raw(1..60).orNull()) { n, b -> Sms(n, b) })
    }

    /** A name that reads like a place must not become one. */
    @Test
    fun geo_nameLikeCoordinates_roundTrips() {
        for (label in listOf("12,5", "12,5(x)", "1,2,3", "a)", "(a")) {
            val place = Geo(48.1, 11.5, label = label)
            PayloadParser.parse(PayloadWriter.write(place)) shouldBe place
        }
    }

    @Test
    fun geo_roundTrips() {
        fun degrees(max: Double) = Arb.double(-max, max).filter { it.isFinite() && (it != 0.0 || 1 / it > 0) }
        val geo =
            Arb.bind(
                degrees(90.0),
                degrees(180.0),
                Arb
                    .double(-500.0, 9_000.0)
                    .filter {
                        it.isFinite() &&
                            (it != 0.0 || 1 / it > 0)
                    }.orNull(),
                word().orNull(),
            ) { lat, lon, alt, label ->
                Geo(lat, lon, alt, label)
            }
        check(arb = geo)
    }

    @Test
    fun event_roundTrips() {
        val dateTime =
            Arb.bind(Arb.localDate(LocalDate.of(1990, 1, 1), LocalDate.of(2090, 12, 31)), Arb.int(0..86_399)) { d, s ->
                LocalDateTime.of(d, LocalTime.ofSecondOfDay(s.toLong()))
            }
        val time =
            Arb.choice(
                Arb.localDate(LocalDate.of(1990, 1, 1), LocalDate.of(2090, 12, 31)).map { EventTime.Day(it) },
                dateTime.map { EventTime.Floating(it) },
                dateTime.map { EventTime.Utc(it) },
                Arb.bind(
                    dateTime,
                    Arb.element("Europe/Paris", "America/New_York", "Asia/Dhaka", "UTC"),
                ) { t, z -> EventTime.InZone(t, z) },
            )
        val event =
            Arb
                .bind(
                    word().orNull(),
                    time.orNull(),
                    time.orNull(),
                    word().orNull(),
                    prose.orNull(),
                ) { s, start, end, loc, desc ->
                    Event(s, start, end, loc, desc)
                }.filter { it.summary != null || it.start != null }
        check(arb = event)
    }

    @Test
    fun text_thatLooksLikeNoTypedCode_roundTrips() {
        val prefixes =
            listOf(
                "WIFI:",
                "MECARD:",
                "BIZCARD:",
                "BEGIN:",
                "MATMSG:",
                "MAILTO:",
                "TEL:",
                "SMS",
                "MMS",
                "GEO:",
                "URLTO:",
                "MEBKM:",
                "HTTP",
            )
        val text =
            raw(1..60)
                .filter { t ->
                    prefixes.none { t.trimStart().startsWith(it, ignoreCase = true) }
                }.map { Text(it) }
        check(arb = text)
    }
}
