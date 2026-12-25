package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.ui.result.rowTitle
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import io.github.upperpanda1.urltoolbox.core.url.webHostOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * @property title null when the item has nothing that names it, and its kind stands in.
 * @property named the title is the name the person gave it.
 * @property says what the title would be without that name. It is never left out: a link called "My bank" still shows
 *   its site.
 * @property goesTo for a short link the person made, the site it leads to.
 */
data class HistoryRow(
    val item: SavedItem,
    val title: String?,
    val named: Boolean = false,
    val says: String? = null,
    val goesTo: String? = null,
)

data class HistoryDay(
    val date: LocalDate,
    val name: DayName,
    val rows: List<HistoryRow>,
)

enum class DayName { Today, Yesterday, Date }

/** Lists of items as days, named by the reader's clock whenever a list arrives. */
class ItemsInDays
    @Inject
    constructor(
        private val clock: Clock,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        operator fun invoke(items: Flow<List<SavedItem>>): Flow<List<HistoryDay>> =
            items.map { historyDays(it, clock.instant(), ZoneId.systemDefault()) }.flowOn(dispatcher)
    }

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
            HistoryDay(date, name, onThatDay.map { it.asRow() })
        }
}

private fun SavedItem.asRow(): HistoryRow {
    val ownShortLink = kind == ItemKind.SHORT_LINK
    // A short link whole, because all of them are on the same few sites.
    val says = if (ownShortLink) revealHidden(content.substringAfter("://")) else title(this)
    val goesTo = if (ownShortLink) longUrl?.let(::webHostOf) else null
    val name = title?.let(::revealHidden) ?: return HistoryRow(this, says, goesTo = goesTo)
    return HistoryRow(this, name, named = true, says, goesTo)
}

/** The site a link really leads to, once unwrapped; for other codes what names them, never a password. */
private fun title(item: SavedItem): String? {
    val site = if (item.contentType == ContentType.URL) item.cleanedUrl?.let(::webHostOf) else null
    return site ?: PayloadParser.parse(item.content, item.format ?: BarcodeFormat.QR_CODE).rowTitle()
}
