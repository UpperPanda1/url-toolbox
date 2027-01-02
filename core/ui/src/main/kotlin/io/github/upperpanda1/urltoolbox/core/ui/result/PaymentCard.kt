package io.github.upperpanda1.urltoolbox.core.ui.result

import io.github.upperpanda1.urltoolbox.core.payload.Iban
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden

internal fun payment(payment: Payload.Payment): PayloadView {
    val account = payment.account
    val isIban = account != null && Iban.hasTheForm(account)
    val rows =
        listOfNotNull(
            payment.to?.let { plain(R.string.result_to, revealHidden(it)) },
            account?.let { RowValue.Code(if (isIban) it.chunked(IBAN_GROUP).joinToString(" ") else it) }?.let {
                PayloadRow(R.string.result_account, it)
            },
            payment.amount?.let {
                plain(R.string.result_amount, listOfNotNull(it, payment.currency).joinToString(" "))
            },
            payment.about?.let { plain(R.string.result_for, revealHidden(it)) },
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
        whole != null ->
            PayloadView(rows, CopyText(whole, R.string.result_copy_code), rows.text(), R.string.result_compare)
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

private const val IBAN_GROUP = 4
