package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.github.upperpanda1.urltoolbox.core.payload.PackData
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.R
import java.time.LocalDate

internal fun product(
    product: Payload.Product,
    today: LocalDate,
) = PayloadView(
    rows =
        listOfNotNull(
            PayloadRow(null, RowValue.Code(product.code)),
            product.upcA?.let { PayloadRow(R.string.result_upc_a, RowValue.Code(it)) },
        ) + product.pack?.rows().orEmpty(),
    copy = CopyText(product.code),
    share = product.code,
    note =
        when {
            !product.checkDigitValid -> R.string.result_bad_check_digit
            product.pack?.useBy?.isBefore(today) == true -> R.string.result_use_by_passed
            else -> null
        },
)

/** What matters in a kitchen comes first. */
private fun PackData.rows(): List<PayloadRow> =
    listOfNotNull(
        day(R.string.result_use_by, useBy),
        day(R.string.result_best_before, bestBefore),
        day(R.string.result_sell_by, sellBy),
        day(R.string.result_packed, packed),
        day(R.string.result_made, made),
        batch?.let { PayloadRow(R.string.result_batch, RowValue.Code(it)) },
        serial?.let { PayloadRow(R.string.result_serial, RowValue.Code(it)) },
    )

private fun day(
    @StringRes label: Int,
    day: LocalDate?,
) = day?.let { PayloadRow(label, RowValue.Time(EventTime.Day(it))) }
