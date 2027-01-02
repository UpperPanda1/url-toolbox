package io.github.upperpanda1.urltoolbox.core.payload

import java.math.BigDecimal

/**
 * The one line that names this code in a list: the network, the person, the number. Never a password or a key. Null when
 * the code has nothing that names it, such as an event without a title.
 */
fun Payload.headline(): String? =
    when (this) {
        is Payload.Link -> url
        is Payload.Text -> text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        is Payload.Wifi -> ssid
        is Payload.Contact -> name ?: organization ?: phones.firstOrNull() ?: emails.firstOrNull()
        is Payload.Email -> to.firstOrNull() ?: subject
        is Payload.Phone -> number
        is Payload.Sms -> numbers.joinToString().ifEmpty { null } ?: body
        is Payload.Geo -> label ?: coordinates
        is Payload.Event -> summary
        is Payload.Product -> code
        is Payload.LoginKey -> listOfNotNull(issuer, account).joinToString(" \u00B7 ").ifEmpty { null }
        is Payload.Esim -> provider
        is Payload.Payment -> to ?: account
        is Payload.BoardingPass -> legs.first().let { "${it.flight} \u00B7 ${it.from} \u2013 ${it.to}" }
    }

/** Only an address or a name to look up: Android writes such a place as 0, 0 (`geo:0,0?q=Main+Street+5`). */
val Payload.Geo.isSearch: Boolean get() = latitude == 0.0 && longitude == 0.0 && label != null

/** "48.8584, 2.2945": never in the 1.0E-5 form, which map apps don't read. */
val Payload.Geo.coordinates: String get() = "${latitude.plain()}, ${longitude.plain()}"

private fun Double.plain(): String = BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()
