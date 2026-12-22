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
                result.format.toBarcodeFormat(),
                result.contentType == BarcodeReader.ContentType.BINARY,
            ).asUpcAWhenZeroLed()
        }
    }.distinctBy { it.text to it.format }

/**
 * An EAN-13 that starts with 0 is a UPC-A with a leading zero (GS1), and zxing-cpp 3.2.2 reports UPC-A
 * symbols that way [measured: emulator, 2026-12-22]. Shown as UPC-A with the 12 digits printed under the
 * bars, as ZXing's own UPC-A reader does.
 */
private fun DecodedBarcode.asUpcAWhenZeroLed(): DecodedBarcode =
    if (format == BarcodeFormat.EAN_13 && text.length == EAN_13_DIGITS && text[0] == '0') {
        copy(text = text.substring(1), format = BarcodeFormat.UPC_A)
    } else {
        this
    }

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
