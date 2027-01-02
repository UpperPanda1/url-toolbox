package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull
import java.util.Currency

/** Bank transfers printed on bills: Europe's (EPC069-12, "BCD") and Switzerland's (QR-bill 2.3, "SPC"). */
internal object BillParsers {
    fun parseEpc(whole: String): Payload.Payment? {
        val lines = whole.trimEnd().lines()

        fun line(number: Int) = lines.getOrNull(number).orNull()
        val head = lines.size in EPC_LINES && lines[0] == "BCD" && lines[1] in setOf("001", "002") && lines[3] == "SCT"
        val account = line(6)?.filterNot { it == ' ' }?.takeIf(Iban::hasTheForm)
        val amount = line(7)?.let { euros.matchEntire(it) ?: return null }?.groupValues?.get(1)
        val to = line(5)
        if (!head || account == null || to == null) return null
        return Payload.Payment(
            to,
            account,
            amount,
            currency = "EUR".takeIf { amount != null },
            about = line(9) ?: line(10),
            isSound = Iban.isSound(account),
        )
    }

    fun parseSwiss(whole: String): Payload.Payment? {
        val lines = whole.lines()

        fun line(number: Int) = lines.getOrNull(number).orNull()
        val fits = lines.size >= SWISS_LINES && lines[1].startsWith("02") && lines[30].trim() == "EPD"
        val account = line(3)?.takeIf { swissAccount.matches(it) }
        val amount = line(18)
        val to = line(5)
        val sound = fits && account != null && to != null && line(19) in setOf("CHF", "EUR") && amount.isAmountOrNone()
        if (!sound) return null
        return Payload.Payment(
            to,
            account,
            amount,
            currency = line(19).takeIf { amount != null },
            about = listOfNotNull(line(28), line(29)).joinToString(" \u00B7 ").orNull(),
            isSound = Iban.isSound(account.orEmpty()),
        )
    }

    private val EPC_LINES = 7..12
    private const val SWISS_LINES = 31
    private val euros = Regex("EUR(\\d{1,9}(?:\\.\\d{1,2})?)")
    private val swissAccount = Regex("(?:CH|LI)[0-9A-Z]{19}")
}

/**
 * What shops show in much of Asia and Latin America: Pix, PayNow, DuitNow and others (EMV QR Code, merchant-presented
 * mode). Objects of two digits for the name, two for the length, and the value; the last is a checksum.
 */
internal object EmvParser {
    fun parse(whole: String): Payload.Payment? {
        val text = whole.trim()
        val objects = objects(text)?.takeIf { it["00"] == "01" && it.keys.last() == CHECKSUM } ?: return null
        val to = objects["59"].orNull()
        val currency = objects["53"]?.toIntOrNull()
        if (to == null || currency == null || objects[CHECKSUM]?.length != CHECKSUM_LENGTH) return null
        val amount = objects["54"]?.takeIf { it.isAmountOrNone() }.orNull()
        return Payload.Payment(
            to,
            account = ACCOUNTS.firstNotNullOfOrNull { id -> objects[id]?.let(::objects)?.get("01") }.orNull(),
            amount,
            currency = (letters(currency) ?: "$currency").takeIf { amount != null },
            about = objects["62"]?.let(::objects)?.get("05").orNull()?.takeIf { it != ASK },
            isSound = objects[CHECKSUM].equals(checksum(text.dropLast(CHECKSUM_LENGTH)), ignoreCase = true),
            whole = text,
        )
    }

    /** In their order, or null when the text isn't made of them to its end, or has one twice. */
    private fun objects(text: String): Map<String, String>? {
        val found = LinkedHashMap<String, String>()
        var at = 0
        while (at < text.length) {
            val head = text.substring(at, minOf(at + HEAD, text.length))
            if (head.length < HEAD || head.any { it !in '0'..'9' }) return null
            val end = at + HEAD + head.substring(2).toInt()
            if (end > text.length || found.put(head.take(2), text.substring(at + HEAD, end)) != null) return null
            at = end
        }
        return found.takeIf { it.isNotEmpty() }
    }

    private fun letters(number: Int): String? =
        Currency.getAvailableCurrencies().filter { it.numericCode == number }.minOfOrNull { it.currencyCode }

    /** CRC-16 with the polynomial 1021 and FFFF to begin with, over all before it and its own name and length. */
    @Suppress("MagicNumber") // The numbers are the definition.
    private fun checksum(text: String): String {
        val sum =
            text.toByteArray().fold(0xFFFF) { start, byte ->
                (0 until 8).fold(start xor ((byte.toInt() and 0xFF) shl 8)) { sum, _ ->
                    (if (sum and 0x8000 != 0) (sum shl 1) xor 0x1021 else sum shl 1) and 0xFFFF
                }
            }
        return sum.toString(16).padStart(CHECKSUM_LENGTH, '0')
    }

    private val ACCOUNTS = (26..51).map { it.toString() }
    private const val CHECKSUM = "63"
    private const val CHECKSUM_LENGTH = 4
    private const val HEAD = 4

    /** Stands for "the payment app asks". */
    private const val ASK = "***"
}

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
private fun String?.isAmountOrNone() = this == null || amount.matches(this)

private val amount = Regex("\\d{1,13}(?:\\.\\d{1,8})?")

/** Account numbers with two check digits behind the country (ISO 13616). */
object Iban {
    private val form = Regex("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}")
    private const val CHECK = 97
    private const val HEAD = 4
    private const val LETTERS_FROM = 10

    fun hasTheForm(account: String): Boolean = form.matches(account)

    /** Country and check digits go to the end, letters count from 10: what is left after dividing by 97 is 1. */
    fun isSound(account: String): Boolean {
        val rest =
            (account.drop(HEAD) + account.take(HEAD)).fold(0) { rest, c ->
                if (c in '0'..'9') (rest * 10 + (c - '0')) % CHECK else (rest * 100 + (c - 'A') + LETTERS_FROM) % CHECK
            }
        return hasTheForm(account) && rest == 1
    }
}
