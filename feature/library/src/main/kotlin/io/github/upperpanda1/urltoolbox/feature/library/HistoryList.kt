package io.github.upperpanda1.urltoolbox.feature.library

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.result.CodeRow
import io.github.upperpanda1.urltoolbox.core.ui.result.look
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/** The saved items under their days, each to tap or to swipe away. */
internal fun LazyListScope.days(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
) {
    val days = state.days.orEmpty()
    // A row that was swiped away and couldn't be deleted comes back.
    val attempt = state.message?.takeIf { it.what == Happened.NotSaved }?.number
    days.forEach { day ->
        item(key = day.date.toString(), contentType = "day") { DayTitle(day, Modifier.animateItem()) }
        items(day.rows, key = { it.item.id }, contentType = { "row" }) { row ->
            val selected = if (state.selected.isEmpty()) null else row.item.id in state.selected
            HistoryItem(row, selected, attempt, onEvent, Modifier.animateItem())
        }
    }
    item(key = "end") { LaunchedEffect(days) { onEvent(LibraryEvent.MoreNeeded) } }
}

@Composable
private fun DayTitle(
    day: HistoryDay,
    modifier: Modifier = Modifier,
) {
    val text =
        when (day.name) {
            DayName.Today -> stringResource(R.string.library_today)
            DayName.Yesterday -> stringResource(R.string.library_yesterday)
            DayName.Date -> remember(day.date) { day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
        }
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier =
            modifier
                .padding(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = Spacing.xs)
                .semantics { heading() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryItem(
    row: HistoryRow,
    selected: Boolean?,
    attempt: Int?,
    onEvent: (LibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = row.item
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    // Not saveable on purpose: the list would remember "swiped away" and show an undone row as gone.
    val swipe = remember(attempt) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    val delete = stringResource(R.string.library_delete)
    val kind =
        stringResource(if (item.kind == ItemKind.SHORT_LINK) UiR.string.short_link else item.contentType.look().name)
    val made = if (item.kind == ItemKind.GENERATED) stringResource(UiR.string.made_code) else null
    val goesTo = row.goesTo?.let { stringResource(R.string.library_goes_to, it) }
    // Under a name, where a link goes comes first: the end of a long line is cut off.
    val what = if (row.named) listOf(goesTo, row.says, made, kind) else listOf(made, kind, goesTo)
    val details = (listOf(row.why.text()) + what + timeOf(item) + times(item)).filterNotNull()
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { DeleteBehind(swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd) },
        onDismiss = { onEvent(LibraryEvent.Delete(item.id)) },
        modifier = modifier,
        gesturesEnabled = selected == null,
    ) {
        CodeRow(
            type = item.contentType,
            title = row.title ?: kind,
            details = details.joinToString(" \u00B7 "),
            onClick = { onEvent(if (selected == null) LibraryEvent.Open(item) else LibraryEvent.Toggled(item.id)) },
            selected = selected,
            onSelect = { onEvent(LibraryEvent.Toggled(item.id)) },
            verdict = item.verdict,
            label = item.labelColor,
            named = row.named,
            modifier =
                Modifier.background(MaterialTheme.colorScheme.surface).semantics {
                    // Swiping rows is taken by TalkBack itself.
                    customActions =
                        listOf(
                            CustomAccessibilityAction(delete) {
                                onEvent(LibraryEvent.Delete(item.id))
                                true
                            },
                        )
                },
        )
    }
}

/** What was found, when the row doesn't show that by itself. */
@Composable
private fun WhyFound.text(): String? =
    when (this) {
        is WhyFound.Text -> revealHidden(text)
        is WhyFound.InTag -> stringResource(R.string.library_in_tag, name)
        is WhyFound.InFolder -> stringResource(R.string.library_in_folder, name)
        WhyFound.Shown, WhyFound.Unclear, WhyFound.OnlySecret -> null
    }

/** What shows behind a row while it is swiped, on the side that opens. */
@Composable
private fun DeleteBehind(atStart: Boolean) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh,
            ).padding(horizontal = Spacing.xl),
        contentAlignment = if (atStart) Alignment.CenterStart else Alignment.CenterEnd,
    ) { Icon(PixelIcons.Delete, contentDescription = null) }
}

/** In the phone's own 12 or 24 hour form. */
@Composable
internal fun timeOf(item: SavedItem): String {
    val context = LocalContext.current
    return remember(item.updatedAt) { DateFormat.getTimeFormat(context).format(Date(item.updatedAt)) }
}

internal fun times(item: SavedItem): String? =
    if (item.kind == ItemKind.SCAN &&
        item.scannedBefore
    ) {
        "${item.scanCount}\u00D7"
    } else {
        null
    }
