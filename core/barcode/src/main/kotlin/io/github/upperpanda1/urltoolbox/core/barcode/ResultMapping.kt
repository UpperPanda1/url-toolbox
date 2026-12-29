package io.github.upperpanda1.urltoolbox.core.barcode

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import zxingcpp.BarcodeReader
import zxingcpp.BarcodeReader.Format

/**
 * zxing-cpp results as plain data, in the order found: codes without text are dropped, and the same
 * code read twice in one image (same text and format) is kept once.
 */
internal fun List<BarcodeReader.Result>.toDecoded(): List<DecodedBarcode> =
    mapNotNull { result ->
        result.text?.takeIf { it.isNotEmpty() }?.let { text ->
            DecodedBarcode(
                text,
                result.format.toBarcodeFormat().takeUnless { result.hasAMarkItsTextLacks() } ?: BarcodeFormat.OTHER,
                result.contentType == BarcodeReader.ContentType.BINARY,
            ).asPrinted()
        }
    }.distinctBy { it.text to it.format }

/**
 * Whether the code begins with the mark (FNC1) that a till or a gate goes by, and the text doesn't show it: the reader
 * writes GS1 fields as `(01)…` only when it knows them all, and digits alone otherwise [measured: its Python package
 * 3.2.2, 2026-12-29]. Such a code goes without its kind, so that nobody draws it again without the mark. The modifiers
 * are those of ISO/IEC 15424, as the reader gives them.
 */
private fun BarcodeReader.Result.hasAMarkItsTextLacks(): Boolean =
    symbologyIdentifier in WITH_A_MARK && text?.startsWith('(') != true

private val WITH_A_MARK =
    setOf("]C1", "]C2", "]d2", "]d3", "]d5", "]d6", "]z1", "]z2", "]z4", "]z5", "]z7", "]z8", "]z10", "]z11")

/**
 * The number as it stands under the bars. zxing-cpp 3.2.2 gives every product code of 12 or 8 digits in the 13 of an
 * EAN-13, as GS1 wants it for computers: a UPC-A as EAN-13 with a 0 in front [measured: emulator, 2026-12-22], a UPC-E
 * by its own name but written out [measured: its Python package, 2026-12-29].
 */
private fun DecodedBarcode.asPrinted(): DecodedBarcode =
    when {
        text.length != EAN_13_DIGITS || text[0] != '0' -> this
        format == BarcodeFormat.EAN_13 -> copy(text = text.substring(1), format = BarcodeFormat.UPC_A)
        format == BarcodeFormat.UPC_E -> copy(text = shortened(text.substring(1)) ?: text)
        else -> this
    }

/**
 * A UPC-A's number as the 8 digits of a UPC-E, or null when it can't be written that way. Where its zeros stand says
 * in which of four ways; `ProductCodes.expandUpcE` is the way back.
 */
private fun shortened(upcA: String): String? =
    WITHOUT_ZEROS.firstNotNullOfOrNull { (pattern, digits) ->
        if (pattern.matches(upcA)) pattern.replace(upcA, digits) else null
    }

private val WITHOUT_ZEROS =
    listOf(
        Regex("([01]\\d\\d)([012])0000(\\d{3})(\\d)") to "$1$3$2$4",
        Regex("([01]\\d{3})00000(\\d\\d)(\\d)") to "$1$2" + "3$3",
        Regex("([01]\\d{4})00000(\\d)(\\d)") to "$1$2" + "4$3",
        Regex("([01]\\d{5})0000([5-9])(\\d)") to "$1$2$3",
    )

private const val EAN_13_DIGITS = 13

/** Variants of one symbology map to one format; anything else, including group values, to OTHER. */
internal fun Format.toBarcodeFormat(): BarcodeFormat =
    when (this) {
        Format.QR_CODE, Format.QR_CODE_MODEL_1, Format.QR_CODE_MODEL_2 -> BarcodeFormat.QR_CODE
        Format.MICRO_QR_CODE -> BarcodeFormat.MICRO_QR_CODE
        Format.RMQR_CODE -> BarcodeFormat.RMQR_CODE
        Format.DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
        Format.AZTEC, Format.AZTEC_CODE, Format.AZTEC_RUNE -> BarcodeFormat.AZTEC
        Format.PDF_417, Format.COMPACT_PDF_417, Format.MICRO_PDF_417 -> BarcodeFormat.PDF_417
        Format.MAXI_CODE -> BarcodeFormat.MAXICODE
        Format.EAN_13, Format.ISBN -> BarcodeFormat.EAN_13
        Format.EAN_8 -> BarcodeFormat.EAN_8
        Format.UPC_A -> BarcodeFormat.UPC_A
        Format.UPC_E -> BarcodeFormat.UPC_E
        Format.CODE_128 -> BarcodeFormat.CODE_128
        Format.CODE_39, Format.CODE_39_STD, Format.CODE_39_EXT, Format.CODE_32, Format.PZN -> BarcodeFormat.CODE_39
        Format.CODE_93 -> BarcodeFormat.CODE_93
        Format.CODABAR -> BarcodeFormat.CODABAR
        Format.ITF, Format.ITF_14 -> BarcodeFormat.ITF
        Format.DATA_BAR, Format.DATA_BAR_OMNI, Format.DATA_BAR_STK, Format.DATA_BAR_STK_OMNI -> BarcodeFormat.DATA_BAR
        Format.DATA_BAR_EXP, Format.DATA_BAR_EXP_STK -> BarcodeFormat.DATA_BAR_EXPANDED
        Format.DATA_BAR_LTD -> BarcodeFormat.DATA_BAR_LIMITED
        else -> BarcodeFormat.OTHER
    }

/**
 * Camera: one code per frame, quick, rotated and inverted codes tried (a few milliseconds more, and
 * light-on-dark codes are common on screens). Image import: up to [DecoderSettings.MAX_CODES_PER_IMAGE]
 * codes, trying harder, because it runs once. The numbers are checked on a phone in M2b.
 */
internal fun DecoderSettings.toOptions(): BarcodeReader.Options =
    when (this) {
        DecoderSettings.CAMERA ->
            BarcodeReader.Options(tryRotate = true, tryInvert = true, tryDownscale = true, maxNumberOfSymbols = 1)
        DecoderSettings.IMAGE ->
            BarcodeReader.Options(
                tryHarder = true,
                tryRotate = true,
                tryInvert = true,
                tryDownscale = true,
                maxNumberOfSymbols = DecoderSettings.MAX_CODES_PER_IMAGE,
            )
    }
