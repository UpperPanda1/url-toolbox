package io.github.upperpanda1.urltoolbox.core.ui.result

import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.nearestDay
import io.github.upperpanda1.urltoolbox.core.ui.R
import java.time.LocalDate

internal fun boardingPass(
    pass: Payload.BoardingPass,
    today: LocalDate,
): PayloadView {
    val rows =
        listOf(plain(R.string.result_name, pass.name)) +
            pass.legs.flatMap { leg ->
                listOfNotNull(
                    plain(R.string.result_flight, leg.flight),
                    plain(R.string.result_route, "${leg.from} \u2013 ${leg.to}"),
                    leg.day?.let { nearestDay(it, today) }?.let {
                        PayloadRow(R.string.result_date, RowValue.DayOfYear(it))
                    },
                    leg.seat?.let { plain(R.string.result_seat, it) },
                )
            }
    return PayloadView(rows, CopyText(rows.text()))
}
