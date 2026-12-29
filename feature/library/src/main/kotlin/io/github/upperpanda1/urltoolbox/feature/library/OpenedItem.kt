package io.github.upperpanda1.urltoolbox.feature.library

import android.text.format.DateFormat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.ui.result.MadeCodeSheet
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultSheet
import io.github.upperpanda1.urltoolbox.core.ui.result.SeenBefore
import io.github.upperpanda1.urltoolbox.core.ui.result.ShortLinkSheet
import java.util.Date

/**
 * The sheet of one saved item, by what it is.
 *
 * @param organise its card for label, folder and tags.
 */
@Composable
internal fun OpenedItem(
    open: OpenItem,
    navigation: ResultNavigation,
    pictures: PictureActions,
    snackbar: SnackbarHostState,
    onEvent: (LibraryEvent) -> Unit,
    organise: @Composable () -> Unit,
) {
    val close = { onEvent(LibraryEvent.SheetClosed) }
    val leaving = navigation.leavingAfter(close)
    val longUrl = open.item.longUrl
    val destination = open.reading.inspection?.takeIf { it.url != null }
    val isKeptLink = open.item.kind == ItemKind.LINK
    val whenMade = stringResource(R.string.library_made_at, dateOf(open.item), timeOf(open.item))
    when {
        open.made != null ->
            MadeCodeSheet(
                open.made,
                open.item.look ?: QrLook.CLASSIC,
                open.reading.inspection,
                pictures,
                snackbar,
                close,
            ) {
                organise()
                Footer(open.item, whenMade, onEvent)
            }
        longUrl != null && destination != null ->
            ShortLinkSheet(open.item.content, longUrl, destination, leaving, close) {
                organise()
                Text(
                    stringResource(R.string.library_short_link_stays),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Footer(open.item, whenMade, onEvent)
            }
        else ->
            ResultSheet(
                open.item.content,
                open.reading.payload,
                open.reading.inspection,
                open.reading.barcode,
                leaving,
                close,
                before = SeenBefore(open.item.verdict, open.reading.putBack),
            ) {
                val saved = if (isKeptLink) R.string.library_saved_at else R.string.library_scanned_at
                val whenSaved = stringResource(saved, dateOf(open.item), timeOf(open.item))
                organise()
                Footer(open.item, listOfNotNull(whenSaved, times(open.item)).joinToString(" \u00B7 "), onEvent)
            }
    }
}

@Composable
private fun Footer(
    item: SavedItem,
    text: String,
    onEvent: (LibraryEvent) -> Unit,
) = ResultFooter(text) {
    TextButton(onClick = { onEvent(LibraryEvent.Delete(item.id)) }) { Text(stringResource(R.string.library_delete)) }
}

@Composable
private fun dateOf(item: SavedItem): String {
    val context = LocalContext.current
    return remember(item.updatedAt) { DateFormat.getMediumDateFormat(context).format(Date(item.updatedAt)) }
}
