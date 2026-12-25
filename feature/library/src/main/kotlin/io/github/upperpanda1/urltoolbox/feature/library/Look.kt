package io.github.upperpanda1.urltoolbox.feature.library

import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.Place

/** The three words under the title (ui-build-plan.md §9.3). */
enum class LibraryWord { ALL, FOLDERS, TAGS }

/**
 * What the reader is looking at.
 *
 * @property place a folder or tag that is open, above its word; [Place.All] while none is.
 */
internal data class Look(
    val word: LibraryWord = LibraryWord.ALL,
    val place: Place = Place.All,
) {
    /** Whether a list of items is on show, and not the folders or tags themselves. */
    val listsItems: Boolean get() = word == LibraryWord.ALL || place != Place.All
}

/** Kept in saved state, so that the reader is still in the same folder after Android stopped the app. */
internal fun SavedStateHandle.savedLook(): Look {
    val id = get<Long>(SAVED_ID) ?: 0
    return Look(
        LibraryWord.entries.firstOrNull { it.name == get<String>(SAVED_WORD) } ?: LibraryWord.ALL,
        when (get<String>(SAVED_PLACE)) {
            FOLDER -> Place.InFolder(id)
            UNSORTED -> Place.Unsorted
            TAG -> Place.WithTag(id)
            else -> Place.All
        },
    )
}

internal fun SavedStateHandle.save(look: Look) {
    set(SAVED_WORD, look.word.name)
    val (name, id) =
        when (val place = look.place) {
            Place.All -> null to 0L
            is Place.InFolder -> FOLDER to place.id
            Place.Unsorted -> UNSORTED to 0L
            is Place.WithTag -> TAG to place.id
        }
    set(SAVED_PLACE, name)
    set(SAVED_ID, id)
}

private const val SAVED_WORD = "library_word"
private const val SAVED_PLACE = "library_place"
private const val SAVED_ID = "library_place_id"
private const val FOLDER = "folder"
private const val UNSORTED = "unsorted"
private const val TAG = "tag"
