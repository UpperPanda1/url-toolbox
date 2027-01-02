package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.github.upperpanda1.urltoolbox.core.payload.Iban
import io.github.upperpanda1.urltoolbox.core.payload.PackData
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.ServiceCode
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.payload.coordinates
import io.github.upperpanda1.urltoolbox.core.payload.isSearch
import io.github.upperpanda1.urltoolbox.core.payload.nearestDay
import io.github.upperpanda1.urltoolbox.core.payload.serviceCode
import io.github.upperpanda1.urltoolbox.core.ui.R
import java.time.LocalDate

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

internal fun product(
    product: Payload.Product,
    today: LocalDate,
) = PayloadView(
    rows =
        listOfNotNull(
            PayloadRow(null, RowValue.Code(product.code)),
            product.upcA?.let { PayloadRow(R.string.result_upc_a, RowValue.Code(it)) },
        ) + product.pack?.rows().orEmpty(),
    copy = CopyText(product.code),
    share = product.code,
    note =
        when {
            !product.checkDigitValid -> R.string.result_bad_check_digit
            product.pack?.useBy?.isBefore(today) == true -> R.string.result_use_by_passed
            else -> null
        },
)

/** What matters in a kitchen comes first. */
private fun PackData.rows(): List<PayloadRow> =
    listOfNotNull(
        day(R.string.result_use_by, useBy),
        day(R.string.result_best_before, bestBefore),
        day(R.string.result_sell_by, sellBy),
        day(R.string.result_packed, packed),
        day(R.string.result_made, made),
        batch?.let { PayloadRow(R.string.result_batch, RowValue.Code(it)) },
        serial?.let { PayloadRow(R.string.result_serial, RowValue.Code(it)) },
    )

private fun day(
    @StringRes label: Int,
    day: LocalDate?,
) = day?.let { PayloadRow(label, RowValue.Time(EventTime.Day(it))) }

/** An export of several keys names none of them, and its own text is nothing a person could read or type. */
internal fun loginKey(key: Payload.LoginKey): PayloadView {
    val isExport = key.issuer == null && key.account == null && !key.uri.startsWith("otpauth:", ignoreCase = true)
    return PayloadView(
        rows =
            listOfNotNull(
                key.issuer?.let { plain(R.string.result_for, it) },
                key.account?.let { plain(R.string.result_account, it) },
                PayloadRow(R.string.result_key, RowValue.Secret(key.secret)).takeIf { !isExport },
            ),
        copy = CopyText(if (isExport) key.uri else key.secret, R.string.result_copy_key, secret = true),
        note = if (isExport) R.string.result_several_keys else null,
    )
}

internal fun esim(esim: Payload.Esim) =
    PayloadView(
        rows =
            listOfNotNull(
                PayloadRow(R.string.result_provider, RowValue.Code(esim.provider)),
                esim.code?.let { PayloadRow(R.string.result_code, RowValue.Secret(it)) },
            ),
        // Whole, because that is what Android's own page asks for.
        copy = CopyText(esim.text, R.string.result_copy_code, secret = true),
    )

internal fun payment(payment: Payload.Payment): PayloadView {
    val account = payment.account
    val isIban = account != null && Iban.hasTheForm(account)
    val rows =
        listOfNotNull(
            payment.to?.let { plain(R.string.result_to, it) },
            account?.let { RowValue.Code(if (isIban) it.chunked(IBAN_GROUP).joinToString(" ") else it) }?.let {
                PayloadRow(R.string.result_account, it)
            },
            payment.amount?.let { plain(R.string.result_amount, listOfNotNull(it, payment.currency).joinToString(" ")) },
            payment.about?.let { plain(R.string.result_for, it) },
        )
    val whole = payment.whole
    return when {
        !payment.isSound ->
            PayloadView(
                rows,
                CopyText(rows.text()),
                warning =
                    PayloadWarning(
                        R.string.result_dont_pay,
                        if (whole == null) R.string.result_wrong_account else R.string.result_wrong_code,
                    ),
            )
        whole != null -> PayloadView(rows, CopyText(whole, R.string.result_copy_code), rows.text(), R.string.result_compare)
        else ->
            PayloadView(
                rows,
                CopyText(account.orEmpty(), R.string.result_copy_account),
                // With a payment app to open, a third key would need a second line.
                rows.text().takeIf { payment.uri == null },
                R.string.result_compare,
            )
    }
}

internal fun boardingPass(
    pass: Payload.BoardingPass,
    today: LocalDate,
): PayloadView {
    val rows =
        listOf(plain(R.string.result_name, pass.name)) +
            pass.legs.flatMap { leg ->
                listOfNotNull(
                    plain(R.string.result_flight, leg.flight),
                    plain(R.string.result_route, "${leg.from} \u2013 ${leg.to}"),
                    leg.day?.let { nearestDay(it, today) }?.let {
                        PayloadRow(R.string.result_date, RowValue.DayOfYear(it))
                    },
                    leg.seat?.let { plain(R.string.result_seat, it) },
                )
            }
    return PayloadView(rows, CopyText(rows.text()))
}

private const val IBAN_GROUP = 4
