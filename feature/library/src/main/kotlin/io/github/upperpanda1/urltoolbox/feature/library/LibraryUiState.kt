package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode

/**
 * What the Library tab shows (ui-build-plan.md §5.5).
 *
 * @property days null until the first look into the database, so an empty library isn't claimed too soon.
 * @property open the item whose sheet shows.
 * @property deleted the item that was just deleted and can still come back.
 */
data class LibraryUiState(
    val days: List<HistoryDay>? = null,
    val open: OpenItem? = null,
    val deleted: Long? = null,
)

/** @property made the code itself, for one the person made. */
data class OpenItem(
    val item: SavedItem,
    val reading: CodeReading,
    val made: MadeCode? = null,
)

sealed interface LibraryEvent {
    data class Open(
        val item: SavedItem,
    ) : LibraryEvent

    data object SheetClosed : LibraryEvent

    data class Delete(
        val id: Long,
    ) : LibraryEvent

    data object UndoDelete : LibraryEvent

    /** The offer to undo has gone. */
    data object DeleteSettled : LibraryEvent

    /** The end of the list came into view. */
    data object MoreNeeded : LibraryEvent
}
