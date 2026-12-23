package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.R

/** One line of a code's card. */
data class PayloadRow(
    /** Null for a text that needs no name, such as a phone number under "Phone number". */
    @param:StringRes val label: Int?,
    val value: RowValue,
)

sealed interface RowValue {
    data class Plain(
        val text: String,
    ) : RowValue

    /** What must be read exactly: numbers, addresses and codes. */
    data class Code(
        val text: String,
    ) : RowValue

    /** A link, its domain in bold as everywhere. */
    data class Link(
        val url: String,
        val registrableDomain: String?,
    ) : RowValue

    /** Hidden until the reader asks for it. */
    data class Secret(
        val text: String,
    ) : RowValue

    data class Named(
        @param:StringRes val text: Int,
    ) : RowValue

    data class Time(
        val time: EventTime,
    ) : RowValue
}

/** What Copy puts on the clipboard, and what the button is called. */
data class CopyText(
    val text: String,
    @param:StringRes val label: Int = R.string.link_copy,
    val secret: Boolean = false,
)

/**
 * What the result sheet shows for a code that isn't a link (ui-build-plan.md §5.4).
 *
 * @property note one line about the code as a whole, such as a check digit that doesn't fit.
 * @property share the text Share sends; null where sharing makes little sense.
 */
data class PayloadView(
    val rows: List<PayloadRow>,
    val copy: CopyText,
    val share: String? = null,
    @param:StringRes val note: Int? = null,
)

/** Null for a link, which has its own card. */
fun payloadView(payload: Payload): PayloadView? =
    when (payload) {
        is Payload.Link -> null
        is Payload.Text ->
            PayloadView(listOf(plain(null, payload.text)), CopyText(payload.text), share = payload.text)
        is Payload.Wifi -> wifi(payload)
        is Payload.Contact -> contact(payload)
        is Payload.Email -> email(payload)
        is Payload.Phone ->
            PayloadView(listOf(PayloadRow(null, RowValue.Code(payload.number))), CopyText(payload.number))
        is Payload.Sms -> sms(payload)
        is Payload.Geo -> geo(payload)
        is Payload.Event -> event(payload)
        is Payload.Product -> product(payload)
    }

internal fun plain(
    @StringRes label: Int?,
    text: String,
) = PayloadRow(label, RowValue.Plain(text))

/** Addresses and numbers, one to a line. */
internal fun exact(
    @StringRes label: Int,
    values: List<String>,
): PayloadRow? = values.takeIf { it.isNotEmpty() }?.let { PayloadRow(label, RowValue.Code(it.joinToString("\n"))) }

internal fun List<PayloadRow>.text(): String =
    joinToString("\n") { row ->
        when (val value = row.value) {
            is RowValue.Plain -> value.text
            is RowValue.Code -> value.text
            is RowValue.Link -> value.url
            is RowValue.Time -> value.time.asText()
            // Passwords have their own button, and names of settings aren't what someone wants to paste.
            is RowValue.Secret, is RowValue.Named -> ""
        }
    }
