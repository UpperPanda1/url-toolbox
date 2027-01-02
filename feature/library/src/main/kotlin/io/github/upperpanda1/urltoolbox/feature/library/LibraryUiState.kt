package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode

/**
 * What the Library tab shows (ui-build-plan.md §5.5, §9).
 *
 * @property ready false until the first look into the database, so an empty library isn't claimed too soon.
 * @property nothingYet nothing was ever saved or sorted, so there is nothing to choose from either.
 * @property opened the folder or tag on show, or null.
 * @property days the items of what is on show; null while they aren't known, or when folders or tags are listed.
 * @property typed what is being searched for.
 * @property answers what [days] were searched for, which can be a letter behind [typed].
 * @property kind the only kind on show, or null for all of the [kinds] there are.
 * @property unsorted how many items are in no folder.
 * @property keepDays after how many days old scans are deleted; null for never.
 * @property selected the ids of the items being selected; empty while nothing is.
 * @property open the item whose sheet shows.
 */
data class LibraryUiState(
    val ready: Boolean = false,
    val nothingYet: Boolean = false,
    val word: LibraryWord = LibraryWord.ALL,
    val opened: OpenPlace? = null,
    val days: List<HistoryDay>? = null,
    val typed: String = "",
    val answers: String = "",
    val kind: ItemKind? = null,
    val kinds: Set<ItemKind> = emptySet(),
    val folders: List<FolderInfo> = emptyList(),
    val unsorted: Int = 0,
    val tags: List<TagInfo> = emptyList(),
    val keepDays: Int? = null,
    val selected: Set<Long> = emptySet(),
    val open: OpenItem? = null,
    val message: LibraryMessage? = null,
) {
    /** The items being selected, as they are now. */
    val selectedItems: List<SavedItem>
        get() =
            days
                .orEmpty()
                .flatMap { it.rows }
                .map { it.item }
                .filter { it.id in selected }
}

sealed interface OpenPlace {
    data class OfFolder(
        val folder: Folder,
    ) : OpenPlace

    /** What is in no folder. */
    data object Unsorted : OpenPlace

    data class OfTag(
        val tag: Tag,
    ) : OpenPlace
}

/** @property made the code itself, for one the person made. */
data class OpenItem(
    val item: SavedItem,
    val reading: CodeReading,
    val made: MadeCode? = null,
)

/**
 * Something to say at the bottom of the screen.
 *
 * @property number tells one message from the next, which may say the same.
 * @property undoable whether Undo is offered.
 */
data class LibraryMessage(
    val number: Int,
    val what: Happened,
    val undoable: Boolean = false,
)

sealed interface Happened {
    data class Deleted(
        val count: Int,
    ) : Happened

    /**
     * @property folder where to; null for out of the folders they were in.
     * @property goAfterDays when scans are deleted that nothing keeps any more, if there are such now.
     */
    data class Moved(
        val count: Int,
        val folder: String?,
        val goAfterDays: Int? = null,
    ) : Happened

    data class TagsChanged(
        val goAfterDays: Int? = null,
    ) : Happened

    /** Too much was selected for other apps to take. */
    data object ListTooLong : Happened

    /** The phone couldn't store a change. */
    data object NotSaved : Happened
}

sealed interface LibraryEvent {
    data class WordChosen(
        val word: LibraryWord,
    ) : LibraryEvent

    data class Typed(
        val text: String,
    ) : LibraryEvent

    /** @property kind null for everything. */
    data class KindChosen(
        val kind: ItemKind?,
    ) : LibraryEvent

    data class PlaceOpened(
        val place: Place,
    ) : LibraryEvent

    /** Out of the open folder or tag; out of a folder in a folder to that one. */
    data object PlaceLeft : LibraryEvent

    /** @property parentId the folder it goes in, or null. */
    data class NewFolder(
        val name: String,
        val parentId: Long?,
    ) : LibraryEvent

    /** Renames the open folder or tag. */
    data class Rename(
        val name: String,
    ) : LibraryEvent

    /** Deletes the open folder or tag, not what is in it. */
    data object DeletePlace : LibraryEvent

    data class Open(
        val item: SavedItem,
    ) : LibraryEvent

    data object SheetClosed : LibraryEvent

    data class Delete(
        val id: Long,
    ) : LibraryEvent

    /** Selects an item, or not any more. The first one starts selecting, the last one ends it. */
    data class Toggled(
        val id: Long,
    ) : SelectionEvent

    data object SelectionEnded : SelectionEvent

    data object DeleteSelected : SelectionEvent

    /** The selected items are too much for one list. */
    data object ListTooLong : LibraryEvent

    /** @property folderId null for no folder. */
    data class MoveSelected(
        val folderId: Long?,
    ) : SelectionEvent

    data class MoveSelectedToNew(
        val name: String,
    ) : SelectionEvent

    data class TagSelected(
        val add: List<String>,
        val remove: Set<Long>,
    ) : SelectionEvent

    data object Undo : LibraryEvent

    /** The message has gone, and with it the offer to undo. */
    data object MessageGone : LibraryEvent

    /** The end of the list came into view. */
    data object MoreNeeded : LibraryEvent
}

/** What is done with several items at once (ui-build-plan.md §9.3). */
sealed interface SelectionEvent : LibraryEvent
