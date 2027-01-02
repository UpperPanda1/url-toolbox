package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/** A bill's code is a list of lines, each with its place: what stands there, or null for nothing. */
private class Lines(
    text: String,
) {
    private val all = text.lines()
    val count: Int get() = all.size

    operator fun get(place: Int): String? = all.getOrNull(place).orNull()
}

/** Bank transfers in Europe, as on bills and posters for donations (EPC069-12 version 3.0, §2.2). */
internal object EpcParser {
    private const val VERSION = 1
    private const val WHAT = 3
    private const val TO = 5
    private const val ACCOUNT = 6
    private const val AMOUNT = 7
    private const val REFERENCE = 9
    private const val MESSAGE = 10
    private val COUNT = 7..12
    private val euros = Regex("EUR(\\d{1,9}(?:\\.\\d{1,2})?)")

    fun parse(whole: String): Payload.Payment? {
        val lines = Lines(whole.trimEnd())
        val account = lines[ACCOUNT]?.filterNot { it == ' ' }?.takeIf(Iban::hasTheForm)
        val amount = lines[AMOUNT]?.let { euros.matchEntire(it)?.groupValues?.get(1) }
        val to = lines[TO]
        val fits =
            lines.count in COUNT &&
                lines[0] == "BCD" &&
                lines[VERSION] in setOf("001", "002") &&
                lines[WHAT] == "SCT" &&
                (lines[AMOUNT] == null || amount != null)
        if (!fits || account == null || to == null) return null
        return Payload.Payment(
            to,
            account,
            amount,
            currency = "EUR".takeIf { amount != null },
            about = lines[REFERENCE] ?: lines[MESSAGE],
            isSound = Iban.isSound(account),
        )
    }
}

/** Switzerland's and Liechtenstein's bills (QR-bill, Implementation Guidelines 2.3, §4.2.2). */
internal object SwissBillParser {
    private const val VERSION = 1
    private const val ACCOUNT = 3
    private const val TO = 5
    private const val AMOUNT = 18
    private const val CURRENCY = 19
    private const val REFERENCE = 28
    private const val MESSAGE = 29
    private const val END = 30
    private val accounts = Regex("(?:CH|LI)[0-9A-Z]{19}")

    fun parse(whole: String): Payload.Payment? {
        val lines = Lines(whole)
        val account = lines[ACCOUNT]?.takeIf { accounts.matches(it) }
        val amount = lines[AMOUNT]
        val to = lines[TO]
        val fits =
            lines[VERSION]?.startsWith("02") == true &&
                lines[END] == "EPD" &&
                lines[CURRENCY] in setOf("CHF", "EUR") &&
                amount.isAmountOrNone()
        if (!fits || account == null || to == null) return null
        return Payload.Payment(
            to,
            account,
            amount,
            currency = lines[CURRENCY].takeIf { amount != null },
            about = listOfNotNull(lines[REFERENCE], lines[MESSAGE]).joinToString(" \u00B7 ").orNull(),
            isSound = Iban.isSound(account),
        )
    }
}
