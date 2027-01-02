package io.github.upperpanda1.urltoolbox.feature.scanner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.SectionTitle
import io.github.upperpanda1.urltoolbox.core.ui.result.CodeRow
import io.github.upperpanda1.urltoolbox.core.ui.result.CodeSheet
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultSheet
import io.github.upperpanda1.urltoolbox.core.ui.result.look
import io.github.upperpanda1.urltoolbox.core.ui.result.rowTitle

/**
 * The result, or the list of codes a picture held, over the scanner.
 *
 * @param organise the card for label, folder and tags of the saved item with this id.
 */
@Composable
internal fun ScanSheets(
    sheet: ScanSheet,
    navigation: ResultNavigation,
    organise: @Composable (Long) -> Unit,
    onEvent: (ScanEvent) -> Unit,
) {
    val close = { onEvent(ScanEvent.SheetClosed) }
    // Closed first, so that Back leads to the camera and not to the same result.
    val leaving = navigation.leavingAfter(close)
    when (sheet) {
        is ScanSheet.Choice ->
            CodeSheet(close) { Column(Modifier.padding(bottom = Spacing.xl)) { CodeList(sheet.codes, onEvent) } }
        is ScanSheet.Result ->
            with(sheet.outcome.reading) {
                ResultSheet(sheet.code.text, payload, inspection, barcode, leaving, close) {
                    sheet.outcome.saved?.let { organise(it.id) }
                    Footer(sheet, onEvent)
                }
            }
    }
}

@Composable
internal fun CodeList(
    codes: List<PictureCode>,
    onEvent: (ScanEvent) -> Unit,
) {
    SectionTitle(
        pluralStringResource(R.plurals.scan_codes_in_picture, codes.size, codes.size),
        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
    )
    codes.forEach { code ->
        val kind =
            stringResource(
                code.payload.type
                    .look()
                    .name,
            )
        CodeRow(
            type = code.payload.type,
            title = code.payload.rowTitle() ?: kind,
            details = "$kind \u00B7 ${code.code.format.shownName()}",
            onClick = { onEvent(ScanEvent.CodePicked(code)) },
        )
    }
}

@Composable
private fun Footer(
    result: ScanSheet.Result,
    onEvent: (ScanEvent) -> Unit,
) {
    val saved = result.outcome.saved
    val text =
        when {
            saved == null ->
                stringResource(
                    when (result.outcome.reading.payload) {
                        is Payload.LoginKey -> R.string.scan_key_not_saved
                        is Payload.Esim -> R.string.scan_esim_not_saved
                        else -> R.string.scan_not_saved
                    },
                )
            saved.scannedBefore -> stringResource(R.string.scan_scanned_before, saved.scanCount)
            else -> stringResource(R.string.scan_saved)
        }
    ResultFooter(text) {
        Row {
            if (result.others != null) {
                TextButton(
                    onClick = { onEvent(ScanEvent.ShowOthers) },
                ) { Text(stringResource(R.string.scan_other_codes)) }
            }
            if (saved == null) {
                TextButton(onClick = { onEvent(ScanEvent.Save) }) { Text(stringResource(R.string.scan_save)) }
            }
        }
    }
}

/** The names printed in shops and manuals; they are the same in every language. */
internal fun BarcodeFormat.shownName(): String =
    when (this) {
        BarcodeFormat.QR_CODE -> "QR code"
        BarcodeFormat.MICRO_QR_CODE -> "Micro QR code"
        BarcodeFormat.RMQR_CODE -> "rMQR code"
        BarcodeFormat.DATA_MATRIX -> "Data Matrix"
        BarcodeFormat.AZTEC -> "Aztec"
        BarcodeFormat.PDF_417 -> "PDF417"
        BarcodeFormat.MAXICODE -> "MaxiCode"
        BarcodeFormat.EAN_13 -> "EAN-13"
        BarcodeFormat.EAN_8 -> "EAN-8"
        BarcodeFormat.UPC_A -> "UPC-A"
        BarcodeFormat.UPC_E -> "UPC-E"
        BarcodeFormat.CODE_128 -> "Code 128"
        BarcodeFormat.CODE_39 -> "Code 39"
        BarcodeFormat.CODE_93 -> "Code 93"
        BarcodeFormat.CODABAR -> "Codabar"
        BarcodeFormat.ITF -> "ITF"
        BarcodeFormat.DATA_BAR, BarcodeFormat.DATA_BAR_EXPANDED, BarcodeFormat.DATA_BAR_LIMITED -> "DataBar"
        BarcodeFormat.OTHER -> "Barcode"
    }
