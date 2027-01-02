package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull
import java.util.Currency

/**
 * What shops show in much of Asia and Latin America: Pix, PayNow, DuitNow and others (EMV QR Code, merchant-presented
 * mode). Objects of two digits for the name, two for the length, and the value; the last is a checksum.
 */
internal object EmvParser {
    fun parse(whole: String): Payload.Payment? {
        val text = whole.trim()
        val objects = objects(text)?.takeIf { it["00"] == "01" && it.keys.last() == CHECKSUM }.orEmpty()
        val to = objects["59"].orNull()
        val currency = objects["53"]?.toIntOrNull()
        val amount = objects["54"]?.removeSuffix(".").orNull()
        val fits = objects[CHECKSUM]?.length == CHECKSUM_LENGTH && amount.isAmountOrNone() && objects["55"] !in FEES
        if (!fits || to == null || currency == null) return null
        return Payload.Payment(
            to,
            account = pixKey(objects),
            amount,
            currency = (letters(currency) ?: "$currency").takeIf { amount != null },
            about =
                objects["62"]
                    ?.let(::objects)
                    ?.get("05")
                    .orNull()
                    ?.takeIf { it != ASK },
            isSound = objects[CHECKSUM].equals(checksum(text.dropLast(CHECKSUM_LENGTH)), ignoreCase = true),
            whole = text,
        )
    }

    /** Every scheme keeps its account in another place. Pix is the one whose manual says where (BR Code 2.0). */
    private fun pixKey(objects: Map<String, String>): String? =
        SCHEMES
            .mapNotNull { objects[it]?.let(::objects) }
            .firstOrNull { it["00"].equals("br.gov.bcb.pix", ignoreCase = true) }
            ?.get("01")
            .orNull()

    /** In their order, or null when the text isn't made of them to its end, or has one twice. */
    private fun objects(text: String): Map<String, String>? {
        val found = LinkedHashMap<String, String>()
        var at = 0
        while (at < text.length) {
            val head = text.substring(at, minOf(at + HEAD, text.length))
            val length = head.drop(NAME).takeIf { head.length == HEAD && head.all { c -> c in '0'..'9' } }?.toInt()
            val value = length?.let { text.drop(at + HEAD).take(it) }?.takeIf { it.length == length }
            if (value == null || found.put(head.take(NAME), value) != null) return null
            at += HEAD + length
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

    private val SCHEMES = (26..51).map { it.toString() }
    private const val CHECKSUM = "63"
    private const val CHECKSUM_LENGTH = 4
    private const val NAME = 2
    private const val HEAD = 4

    /** A fee comes on top of the amount: a fixed one, or one in per cent. */
    private val FEES = setOf("02", "03")

    /** Stands for "the payment app asks". */
    private const val ASK = "***"
}
