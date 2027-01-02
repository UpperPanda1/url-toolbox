package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.DeleteResult
import io.github.upperpanda1.urltoolbox.core.data.LibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.Undo
import io.github.upperpanda1.urltoolbox.core.data.cleanName
import io.github.upperpanda1.urltoolbox.feature.library.organise.moveToNew
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the reader changes in the Library, what is said about it, and how the last change is taken back. */
internal class LibraryChanges(
    private val library: LibraryBrowser,
    private val organise: OrganiseRepository,
    private val scope: CoroutineScope,
) {
    private class Offer(
        val message: LibraryMessage,
        val undo: Undo?,
    )

    private val offer = MutableStateFlow<Offer?>(null)

    val message: Flow<LibraryMessage?> = offer.map { it?.message }

    fun delete(ids: Set<Long>) {
        scope.launch {
            when (val result = library.delete(ids)) {
                is DeleteResult.Done -> say(Happened.Deleted(result.count), result.undo)
                DeleteResult.NothingThere -> Unit
                DeleteResult.Failed -> say(Happened.NotSaved)
            }
        }
    }

    /**
     * @param folder where to, or null for no folder; [name] is what it is called.
     * @param goAfterDays see [Happened.Moved].
     */
    fun move(
        ids: Set<Long>,
        folder: Long?,
        name: String?,
        goAfterDays: Int?,
    ) = undoable(Happened.Moved(ids.size, name, goAfterDays)) { organise.move(ids, folder) }

    fun moveToNew(
        ids: Set<Long>,
        name: String,
    ) = undoable(Happened.Moved(ids.size, cleanName(name))) { organise.moveToNew(ids, name) }

    fun tag(
        ids: Set<Long>,
        change: LibraryEvent.TagSelected,
        goAfterDays: Int?,
    ) {
        if (change.add.isEmpty() && change.remove.isEmpty()) return
        undoable(Happened.TagsChanged(goAfterDays)) { organise.changeTags(ids, change.add, change.remove) }
    }

    /** A change that can't be taken back. [store] is false when the phone couldn't store it. */
    fun change(store: suspend OrganiseRepository.() -> Boolean) {
        scope.launch { if (!organise.store()) say(Happened.NotSaved) }
    }

    /** Nothing was changed: what was selected is too much for one list. */
    fun sayListTooLong() = say(Happened.ListTooLong)

    /** When it fails the offer stands: there may be room later. */
    fun undo() {
        val undo = offer.value?.undo ?: return
        offer.value = null
        scope.launch { if (!undo.undo()) say(Happened.NotSaved, undo) }
    }

    fun forget() {
        offer.value = null
    }

    private fun undoable(
        what: Happened,
        store: suspend () -> Undo?,
    ) {
        scope.launch { store()?.let { say(what, it) } ?: say(Happened.NotSaved) }
    }

    /** Replaces what was said before, and the offer to undo it. */
    private fun say(
        what: Happened,
        undo: Undo? = null,
    ) {
        numbered += 1
        offer.update { Offer(LibraryMessage(numbered, what, undoable = undo != null), undo) }
    }

    private var numbered = 0
}

internal suspend fun OrganiseRepository.rename(
    place: OpenPlace,
    name: String,
): Boolean =
    when (place) {
        is OpenPlace.OfFolder -> renameFolder(place.folder.id, name) != NameResult.Failed
        is OpenPlace.OfTag -> renameTag(place.tag.id, name) != NameResult.Failed
        OpenPlace.Unsorted -> true
    }

internal suspend fun OrganiseRepository.delete(place: OpenPlace): Boolean =
    when (place) {
        is OpenPlace.OfFolder -> deleteFolder(place.folder.id)
        is OpenPlace.OfTag -> deleteTag(place.tag.id)
        OpenPlace.Unsorted -> true
    }
