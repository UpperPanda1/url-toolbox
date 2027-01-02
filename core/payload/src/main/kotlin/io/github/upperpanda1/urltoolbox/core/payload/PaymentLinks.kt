package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/**
 * Links that a payment app opens: India's UPI, and Bitcoin (BIP 21). The app gets the link as it is, so one that holds
 * more than the card could say stays a text.
 */
internal object PaymentLinks {
    fun parseUpi(whole: String): Payload.Payment? {
        val fields = fieldsOf(whole).takeIf { whole.startsWith("upi://pay?", ignoreCase = true) }.orEmpty()
        val account = fields["pa"].orNull()
        val amount = fields["am"].orNull()
        val currency = fields["cu"].orNull() ?: "INR"
        if (account == null || !amount.isAmountOrNone() || !threeLetters.matches(currency)) return null
        return Payload.Payment(
            fields["pn"].orNull(),
            account,
            amount,
            currency.takeIf { amount != null },
            fields["tn"].orNull(),
            uri = whole.trim(),
        )
    }

    fun parseBitcoin(whole: String): Payload.Payment? {
        val account = whole.trim().substringAfter(':').substringBefore('?')
        val fields = fieldsOf(whole)
        val amount = fields?.get("amount").orNull()
        // Others can be a second way to pay (`lightning`), or must be understood (`req-`).
        val isKnown = fields != null && known.containsAll(fields.keys)
        if (!isKnown || !address.matches(account) || !amount.isAmountOrNone()) return null
        return Payload.Payment(
            fields["label"].orNull(),
            account,
            amount,
            "BTC".takeIf { amount != null },
            fields["message"].orNull(),
            uri = whole.trim(),
        )
    }

    /** Null when two apps could read it in two ways. */
    private fun fieldsOf(uri: String): Map<String, String>? =
        if ('#' in uri || UriFields.hasOneTwice(uri)) null else UriFields.of(uri)

    private val known = setOf("amount", "label", "message")
    private val address = Regex("[A-Za-z0-9]{14,100}")
    private val threeLetters = Regex("[A-Za-z]{3}")
}

/** Shown as the code has it, so it must be a plain number: no sign, no exponent, no comma. */
internal fun String?.isAmountOrNone() = this == null || amount.matches(this)

private val amount = Regex("\\d{1,13}(?:\\.\\d{1,8})?")
