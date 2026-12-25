package io.github.upperpanda1.urltoolbox.feature.library

import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.model.ItemKind

/** The three words under the title (ui-build-plan.md §9.3). */
enum class LibraryWord { ALL, FOLDERS, TAGS }

/**
 * What the reader is looking at.
 *
 * @property place a folder or tag that is open, above its word; [Place.All] while none is.
 * @property typed what stands in the search field. It stays there while a folder is looked at; see [search].
 * @property kind the one kind of item that All shows, or null for every kind.
 */
internal data class Look(
    val word: LibraryWord = LibraryWord.ALL,
    val place: Place = Place.All,
    val typed: String = "",
    val kind: ItemKind? = null,
) {
    /** Whether a list of items is on show, and not the folders or tags themselves. */
    val listsItems: Boolean get() = word == LibraryWord.ALL || place != Place.All

    /** What the list is searched for: only All can be searched. */
    val search: String get() = typed.takeIf { word == LibraryWord.ALL && place == Place.All }.orEmpty()

    /** Whether the list for [other] can stand in until the one for this is there, as it does while typing goes on. */
    fun isLike(other: Look) = word == other.word && place == other.place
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
        get<String>(SAVED_TYPED).orEmpty(),
        ItemKind.entries.firstOrNull { it.name == get<String>(SAVED_KIND) },
    )
}

internal fun SavedStateHandle.save(look: Look) {
    set(SAVED_WORD, look.word.name)
    set(SAVED_TYPED, look.typed)
    set(SAVED_KIND, look.kind?.name)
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
private const val SAVED_TYPED = "library_typed"
private const val SAVED_KIND = "library_kind"
private const val FOLDER = "folder"
private const val UNSORTED = "unsorted"
private const val TAG = "tag"
