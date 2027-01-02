package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * What a code says, typed. Each case holds exactly what its result card shows (M2a plan, "What M2a
 * hands to the M2b screens"). Text fields are null when the code doesn't have them, never empty.
 */
sealed interface Payload {
    val type: ContentType

    /** A web link, as written in the code (a `URLTO:` or `MEBKM:` wrapper removed). */
    data class Link(
        val url: String,
    ) : Payload {
        override val type get() = ContentType.URL
    }

    /** Anything that isn't one of the other kinds, and any typed code too broken to read. */
    data class Text(
        val text: String,
    ) : Payload {
        override val type get() = ContentType.TEXT
    }

    data class Wifi(
        val ssid: String,
        val password: String?,
        val security: WifiSecurity,
        val hidden: Boolean,
    ) : Payload {
        override val type get() = ContentType.WIFI
    }

    /**
     * A contact card. [name] is the name as shown ("Sean Owen"); [familyName] and [givenName] are the
     * parts, when the code has them. [address] is one line, its parts joined with ", ".
     */
    data class Contact(
        val name: String?,
        val familyName: String? = null,
        val givenName: String? = null,
        val organization: String? = null,
        val title: String? = null,
        val phones: List<String> = emptyList(),
        val emails: List<String> = emptyList(),
        val urls: List<String> = emptyList(),
        val address: String? = null,
        val note: String? = null,
    ) : Payload {
        override val type get() = ContentType.CONTACT
    }

    /** An email to write. Line breaks in [body] are `\n`. */
    data class Email(
        val to: List<String>,
        val cc: List<String> = emptyList(),
        val bcc: List<String> = emptyList(),
        val subject: String? = null,
        val body: String? = null,
    ) : Payload {
        override val type get() = ContentType.EMAIL
    }

    data class Phone(
        val number: String,
    ) : Payload {
        override val type get() = ContentType.PHONE
    }

    /** A text message to write. Line breaks in [body] are `\n`. */
    data class Sms(
        val numbers: List<String>,
        val body: String? = null,
    ) : Payload {
        override val type get() = ContentType.SMS
    }

    /**
     * A place: WGS 84 degrees (RFC 5870), metres for [altitude], and an optional search [label].
     * Coordinates are finite and in range (latitude −90..90, longitude −180..180).
     */
    data class Geo(
        val latitude: Double,
        val longitude: Double,
        val altitude: Double? = null,
        val label: String? = null,
    ) : Payload {
        init {
            require(latitude in -MAX_LATITUDE..MAX_LATITUDE && longitude in -MAX_LONGITUDE..MAX_LONGITUDE) {
                "coordinates out of range"
            }
            require(altitude == null || altitude.isFinite()) { "altitude must be finite" }
        }

        override val type get() = ContentType.GEO

        companion object {
            const val MAX_LATITUDE = 90.0
            const val MAX_LONGITUDE = 180.0
        }
    }

    data class Event(
        val summary: String?,
        val start: EventTime?,
        val end: EventTime? = null,
        val location: String? = null,
        val description: String? = null,
    ) : Payload {
        override val type get() = ContentType.EVENT
    }

    /**
     * A product number from an EAN or UPC code. [checkDigitValid] is false when the last digit doesn't
     * match the others (GS1 mod 10); [upcA] is the 12-digit form of a UPC-E code; [pack] is what codes with GS1's
     * fields say beside the number.
     */
    data class Product(
        val code: String,
        val format: BarcodeFormat,
        val checkDigitValid: Boolean,
        val upcA: String? = null,
        val pack: PackData? = null,
    ) : Payload {
        override val type get() = ContentType.PRODUCT
    }

    /**
     * What an authenticator makes login codes from, or an authenticator's export of several ([issuer] and [account] are
     * null then). Whoever has [secret] can make them, too ([isSecret]).
     *
     * @property uri the whole code, for the app that reads it.
     */
    data class LoginKey(
        val issuer: String?,
        val account: String?,
        val secret: String,
        val uri: String,
    ) : Payload {
        override val type get() = ContentType.LOGIN_KEY
    }

    /** What fetches an eSIM from its [provider]'s server. [code] is null when the phone itself is all it needs. */
    data class Esim(
        val provider: String,
        val code: String?,
        val text: String,
    ) : Payload {
        override val type get() = ContentType.ESIM
    }

    /**
     * Money to be sent. Every text is as the code has it: nothing is worked out or rounded.
     *
     * @property account an IBAN without spaces, or what else the money goes to.
     * @property about reference and message.
     * @property isSound false when the code's own check number says that something in it is wrong.
     * @property uri the code, when it is a link that a payment app opens.
     * @property whole the code, when payment apps take it pasted as it is.
     */
    data class Payment(
        val to: String?,
        val account: String?,
        val amount: String? = null,
        val currency: String? = null,
        val about: String? = null,
        val isSound: Boolean = true,
        val uri: String? = null,
        val whole: String? = null,
    ) : Payload {
        override val type get() = ContentType.PAYMENT
    }

    data class BoardingPass(
        val name: String,
        val legs: List<FlightLeg>,
    ) : Payload {
        override val type get() = ContentType.BOARDING_PASS
    }
}

/** The security a Wi-Fi code names (`T:`). WPA covers WPA and WPA2 personal; WPA3 is SAE. */
enum class WifiSecurity { OPEN, WEP, WPA, WPA3, ENTERPRISE }

/** An event time in one of iCalendar's forms (RFC 5545 §3.3.4, §3.3.5). */
sealed interface EventTime {
    /** A whole day (`VALUE=DATE`), so the event is all day. */
    data class Day(
        val date: LocalDate,
    ) : EventTime

    /** Local time with no zone ("floating"): the same clock time wherever the reader is. */
    data class Floating(
        val dateTime: LocalDateTime,
    ) : EventTime

    /** A UTC time (written with a trailing `Z`). */
    data class Utc(
        val dateTime: LocalDateTime,
    ) : EventTime

    /** Local time in a named zone (`TZID=Europe/Paris`); the name is kept as written. */
    data class InZone(
        val dateTime: LocalDateTime,
        val zoneId: String,
    ) : EventTime
}
