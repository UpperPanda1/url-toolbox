package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.ui.result.rowTitle
import io.github.upperpanda1.urltoolbox.core.url.webHostOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** @property title null when the item has nothing that names it, and its kind stands in. */
data class HistoryRow(
    val item: SavedItem,
    val title: String?,
)

data class HistoryDay(
    val date: LocalDate,
    val name: DayName,
    val rows: List<HistoryRow>,
)

enum class DayName { Today, Yesterday, Date }

/** Splits items, newest first, into the days they were last scanned on, as the calendar in [zone] has them. */
fun historyDays(
    items: List<SavedItem>,
    now: Instant,
    zone: ZoneId,
): List<HistoryDay> {
    val today = now.atZone(zone).toLocalDate()
    return items
        .groupBy { Instant.ofEpochMilli(it.updatedAt).atZone(zone).toLocalDate() }
        .map { (date, onThatDay) ->
            val name =
                when (date) {
                    today -> DayName.Today
                    today.minusDays(1) -> DayName.Yesterday
                    else -> DayName.Date
                }
            HistoryDay(date, name, onThatDay.map { HistoryRow(it, title(it)) })
        }
}

/** The site a link really leads to, once unwrapped; for other codes what names them, never a password. */
private fun title(item: SavedItem): String? {
    val site = if (item.contentType == ContentType.URL) item.cleanedUrl?.let(::webHostOf) else null
    return site ?: PayloadParser.parse(item.content, item.format ?: BarcodeFormat.QR_CODE).rowTitle()
}
