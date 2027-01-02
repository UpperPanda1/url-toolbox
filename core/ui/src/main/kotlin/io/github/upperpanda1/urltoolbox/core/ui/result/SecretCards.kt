package io.github.upperpanda1.urltoolbox.core.ui.result

import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.R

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
