package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.ServiceCode
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.payload.coordinates
import io.github.upperpanda1.urltoolbox.core.payload.isSearch
import io.github.upperpanda1.urltoolbox.core.payload.serviceCode
import io.github.upperpanda1.urltoolbox.core.ui.R

internal fun wifi(wifi: Payload.Wifi): PayloadView {
    val password = wifi.password?.takeIf { it.isNotEmpty() }
    return PayloadView(
        rows =
            listOfNotNull(
                plain(R.string.result_network, wifi.ssid),
                PayloadRow(R.string.result_security, RowValue.Named(wifi.security.label())),
                password?.let { PayloadRow(R.string.result_password, RowValue.Secret(it)) },
            ),
        copy =
            if (password != null) {
                CopyText(password, R.string.result_copy_password, secret = true)
            } else {
                CopyText(wifi.ssid, R.string.result_copy_name)
            },
    )
}

@StringRes
private fun WifiSecurity.label(): Int =
    when (this) {
        WifiSecurity.OPEN -> R.string.result_security_open
        WifiSecurity.WEP -> R.string.result_security_wep
        WifiSecurity.WPA -> R.string.result_security_wpa
        WifiSecurity.WPA3 -> R.string.result_security_wpa3
        WifiSecurity.ENTERPRISE -> R.string.result_security_enterprise
    }

internal fun contact(contact: Payload.Contact): PayloadView {
    val rows =
        listOfNotNull(
            contact.name?.let { plain(R.string.result_name, it) },
            contact.organization?.let { plain(R.string.result_company, it) },
            contact.title?.let { plain(R.string.result_job, it) },
            exact(R.string.result_phone, contact.phones),
            exact(R.string.result_email, contact.emails),
            exact(R.string.result_website, contact.urls),
            contact.address?.let { plain(R.string.result_address, it) },
            contact.note?.let { plain(R.string.result_note, it) },
        )
    return PayloadView(rows, CopyText(rows.text()))
}

internal fun email(email: Payload.Email) =
    PayloadView(
        rows =
            listOfNotNull(
                exact(R.string.result_to, email.to),
                // Shown so that nobody writes to an address they didn't see.
                exact(R.string.result_cc, email.cc),
                exact(R.string.result_bcc, email.bcc),
                email.subject?.let { plain(R.string.result_subject, it) },
                email.body?.let { plain(R.string.result_message, it) },
            ),
        copy =
            CopyText(
                email.to.joinToString().ifEmpty { listOfNotNull(email.subject, email.body).joinToString("\n") },
            ),
    )

internal fun phone(phone: Payload.Phone): PayloadView {
    val code = phone.serviceCode()
    return PayloadView(
        rows = listOf(PayloadRow(null, RowValue.Code(phone.number))),
        copy = CopyText(phone.number),
        note = if (code == ServiceCode.Other) R.string.result_service_code else null,
        name = if (code != null) R.string.kind_service_code else null,
        warning =
            (code as? ServiceCode.ForwardsCalls)?.let {
                PayloadWarning(R.string.result_forwards_title, R.string.result_forwards_text, it.to)
            },
    )
}

internal fun sms(sms: Payload.Sms) =
    PayloadView(
        rows =
            listOfNotNull(
                exact(R.string.result_to, sms.numbers),
                sms.body?.let { plain(R.string.result_message, it) },
            ),
        copy = CopyText(sms.body ?: sms.numbers.joinToString()),
    )

internal fun geo(place: Payload.Geo) =
    PayloadView(
        rows =
            listOfNotNull(
                place.label?.let { plain(R.string.result_name, it) },
                PayloadRow(R.string.result_coordinates, RowValue.Code(place.coordinates)).takeIf { !place.isSearch },
            ),
        copy = CopyText(if (place.isSearch) place.label.orEmpty() else place.coordinates),
    )

internal fun event(event: Payload.Event): PayloadView {
    val rows =
        listOfNotNull(
            event.summary?.let { plain(R.string.result_what, it) },
            event.start?.let { PayloadRow(R.string.result_starts, RowValue.Time(it)) },
            event.shownEnd()?.let { PayloadRow(R.string.result_ends, RowValue.Time(it)) },
            event.location?.let { plain(R.string.result_where, it) },
            event.description?.let { plain(R.string.result_note, it) },
        )
    return PayloadView(rows, CopyText(rows.text()))
}

/** iCalendar's end of an all-day event is the day after its last one (RFC 5545 §3.6.1); people mean the last. */
private fun Payload.Event.shownEnd(): EventTime? {
    val last = (end as? EventTime.Day)?.date?.minusDays(1) ?: return end
    val first = (start as? EventTime.Day)?.date
    return if (first != null && last <= first) null else EventTime.Day(last)
}
