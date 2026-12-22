package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat

/** EAN-13, EAN-8, UPC-A and UPC-E numbers: length, GS1 mod-10 check digit, UPC-E to UPC-A. */
internal object ProductCodes {
    fun parse(
        code: String,
        format: BarcodeFormat,
    ): Payload.Product? {
        if (code.isEmpty() || code.any { it !in '0'..'9' }) return null
        return when (format) {
            BarcodeFormat.EAN_13 -> fixed(code, format, EAN_13_LENGTH)
            BarcodeFormat.EAN_8 -> fixed(code, format, EAN_8_LENGTH)
            BarcodeFormat.UPC_A -> fixed(code, format, UPC_A_LENGTH)
            BarcodeFormat.UPC_E -> upcE(code)
            else -> null
        }
    }

    private fun fixed(
        code: String,
        format: BarcodeFormat,
        length: Int,
    ) = if (code.length == length) Payload.Product(code, format, checkDigitValid(code)) else null

    /** UPC-E is 8 digits: number system, six digits, check digit (the check digit is UPC-A's). */
    private fun upcE(code: String): Payload.Product? {
        if (code.length != UPC_E_LENGTH) return null
        val upcA = expandUpcE(code)
        return Payload.Product(code, BarcodeFormat.UPC_E, checkDigitValid(upcA), upcA)
    }

    /**
     * ZXing's `UPCEReader.convertUPCEtoUPCA`: the sixth digit says where the zeros go. The numbers are
     * digit positions in the code; naming each one would hide the rule it copies.
     */
    @Suppress("MagicNumber")
    internal fun expandUpcE(code: String): String {
        val d = code.substring(1, 7)
        val middle =
            when (val last = d[5]) {
                '0', '1', '2' -> d.substring(0, 2) + last + "0000" + d.substring(2, 5)
                '3' -> d.substring(0, 3) + "00000" + d.substring(3, 5)
                '4' -> d.substring(0, 4) + "00000" + d[4]
                else -> d.substring(0, 5) + "0000" + last
            }
        return code[0] + middle + code[7]
    }

    /** GS1: weights 3 and 1 from the right of the payload digits; the check makes the sum a multiple of 10. */
    internal fun checkDigitValid(code: String): Boolean {
        val payload = code.dropLast(1)
        val sum =
            payload.reversed().withIndex().sumOf { (i, c) ->
                (c - '0') * if (i % 2 == 0) ODD_WEIGHT else EVEN_WEIGHT
            }
        return (TEN - sum % TEN) % TEN == code.last() - '0'
    }

    private const val EAN_13_LENGTH = 13
    private const val EAN_8_LENGTH = 8
    private const val UPC_A_LENGTH = 12
    private const val UPC_E_LENGTH = 8
    private const val ODD_WEIGHT = 3
    private const val EVEN_WEIGHT = 1
    private const val TEN = 10
}
