package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/** Links that a payment app opens: India's UPI, and Bitcoin (BIP 21). */
internal object PaymentLinks {
    fun parseUpi(whole: String): Payload.Payment? {
        if (!whole.startsWith("upi://pay?", ignoreCase = true) || UriFields.hasOneTwice(whole)) return null
        val fields = UriFields.of(whole)
        val amount = fields["am"].orNull()?.takeIf { it.isAmountOrNone() }
        return fields["pa"].orNull()?.let { account ->
            val currency = (fields["cu"].orNull() ?: "INR").takeIf { amount != null }
            Payload.Payment(fields["pn"].orNull(), account, amount, currency, fields["tn"].orNull(), uri = whole.trim())
        }
    }

    fun parseBitcoin(whole: String): Payload.Payment? {
        val account = whole.trim().substringAfter(':').substringBefore('?')
        if (!address.matches(account) || UriFields.hasOneTwice(whole)) return null
        val fields = UriFields.of(whole)
        val amount = fields["amount"].orNull()?.takeIf { it.isAmountOrNone() }
        return Payload.Payment(
            fields["label"].orNull(),
            account,
            amount,
            "BTC".takeIf { amount != null },
            fields["message"].orNull(),
            uri = whole.trim(),
        )
    }

    private val address = Regex("[A-Za-z0-9]{14,100}")
}

/** Shown as the code has it, so it must be a plain number: no sign, no exponent, no comma. */
internal fun String?.isAmountOrNone() = this == null || amount.matches(this)

private val amount = Regex("\\d{1,13}(?:\\.\\d{1,8})?")
