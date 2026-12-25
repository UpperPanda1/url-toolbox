package io.github.upperpanda1.urltoolbox.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.LibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.data.Undo
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Everything saved, newest first, whole or by folder or tag. The database is only watched while the tab is on screen,
 * which also names the days anew each time: a list left open overnight must not call yesterday today.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        private val library: LibraryBrowser,
        private val organise: OrganiseRepository,
        settings: SettingsRepository,
        private val openSaved: OpenSavedItem,
        private val inDays: ItemsInDays,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val look = MutableStateFlow(savedState.savedLook())
        private val limit = MutableStateFlow(PAGE)
        private val open = MutableStateFlow<OpenItem?>(null)
        private val offer = MutableStateFlow<Offer?>(null)
        private var opening: Job? = null

        /** How many items the list holds, to tell whether there may be more. */
        @Volatile
        private var loaded = 0

        /** The kind that was chosen may be gone: its last item was deleted. Then it is everything again. */
        private val looking: Flow<Look> =
            combine(look, library.kinds) { look, kinds -> if (look.kind in kinds) look else look.copy(kind = null) }
                .distinctUntilChanged()

        /** Asks when typing pauses, but shows everything at once when the field is emptied. */
        private val listing: Flow<Listing> =
            combine(looking.debounce { if (it.search.isBlank()) 0L else TYPING_MS }, limit, ::Pair)
                .flatMapLatest { (look, limit) ->
                    if (look.listsItems) {
                        val items = library.at(look, limit).onEach { loaded = it.size }
                        inDays(items, look.search).map { Listing(look, it) }
                    } else {
                        flowOf(Listing(look, null))
                    }
                }

        private val shelves: Flow<Shelves> =
            combine(
                organise.folders,
                organise.unsorted,
                organise.tags,
                library.kinds,
                settings.historyRetention,
            ) { folders, unsorted, tags, kinds, retention ->
                Shelves(folders, unsorted, tags, kinds, retention.days)
            }

        val uiState: StateFlow<LibraryUiState> =
            combine(looking, listing, shelves, open, offer) { look, listing, shelves, open, offer ->
                val opened = shelves.opened(look.place)
                LibraryUiState(
                    ready = true,
                    nothingYet = shelves.kinds.isEmpty() && shelves.folders.isEmpty() && shelves.tags.isEmpty(),
                    word = look.word,
                    opened = opened,
                    // Never the items of another place, not even until this one's are there.
                    days =
                        listing.days.takeIf {
                            listing.look.isLike(look) &&
                                (look.place == Place.All || opened != null)
                        },
                    typed = look.typed,
                    answers = listing.look.search,
                    kind = look.kind,
                    kinds = shelves.kinds,
                    folders = shelves.folders,
                    unsorted = shelves.unsorted,
                    tags = shelves.tags,
                    keepDays = shelves.keepDays,
                    open = open,
                    message = offer?.message,
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                with(look.value) { LibraryUiState(word = word, typed = typed) },
            )

        fun onEvent(event: LibraryEvent) {
            when (event) {
                is LibraryEvent.WordChosen -> lookAt(look.value.copy(word = event.word, place = Place.All))
                is LibraryEvent.Typed -> lookAt(look.value.copy(typed = event.text))
                is LibraryEvent.KindChosen -> lookAt(look.value.copy(kind = event.kind))
                is LibraryEvent.PlaceOpened -> lookAt(look.value.copy(place = event.place))
                LibraryEvent.PlaceLeft -> lookAt(look.value.copy(place = outOf(uiState.value.opened)))
                is LibraryEvent.NewFolder ->
                    change { organise.createFolder(event.name, event.parentId) !is NameResult.Failed }
                is LibraryEvent.Rename -> uiState.value.opened?.let { change { organise.rename(it, event.name) } }
                LibraryEvent.DeletePlace -> uiState.value.opened?.let(::deletePlace)
                is LibraryEvent.Open -> show(event.item)
                LibraryEvent.SheetClosed -> close()
                is LibraryEvent.Delete -> delete(event.id)
                LibraryEvent.Undo -> undo()
                LibraryEvent.MessageGone -> offer.value = null
                LibraryEvent.MoreNeeded -> limit.update { if (loaded >= it) it + PAGE else it }
            }
        }

        private fun lookAt(next: Look) {
            limit.value = PAGE
            look.value = next
            savedState.save(next)
        }

        /** Out of it first, so that nobody sees a folder that is gone. */
        private fun deletePlace(place: OpenPlace) {
            lookAt(look.value.copy(place = outOf(place)))
            change { organise.delete(place) }
        }

        private fun change(store: suspend () -> Boolean) {
            viewModelScope.launch { if (!store()) say(Happened.NotSaved) }
        }

        /** Replaces what was said before, and the offer to undo it. */
        private fun say(
            what: Happened,
            undo: Undo? = null,
        ) = offer.update { Offer(LibraryMessage((it?.message?.number ?: 0) + 1, what), undo) }

        private fun show(item: SavedItem) {
            opening?.cancel()
            opening = viewModelScope.launch { open.value = openSaved(item) }
        }

        private fun close() {
            opening?.cancel()
            open.value = null
        }

        private fun delete(id: Long) {
            close()
            viewModelScope.launch { library.delete(setOf(id))?.let { say(Happened.Deleted(1), it) } }
        }

        private fun undo() {
            val last = offer.value ?: return
            offer.value = null
            viewModelScope.launch { last.undo?.undo() }
        }

        /** The items found when looking at [look]. */
        private class Listing(
            val look: Look,
            val days: List<HistoryDay>?,
        )

        /** What there is to choose from. */
        private class Shelves(
            val folders: List<FolderInfo>,
            val unsorted: Int,
            val tags: List<TagInfo>,
            val kinds: Set<ItemKind>,
            val keepDays: Int?,
        ) {
            /** Null for a folder or tag that is gone. */
            fun opened(place: Place): OpenPlace? =
                when (place) {
                    Place.All -> null
                    Place.Unsorted -> OpenPlace.Unsorted
                    is Place.InFolder ->
                        folders.firstOrNull { it.folder.id == place.id }?.let { OpenPlace.OfFolder(it.folder) }
                    is Place.WithTag -> tags.firstOrNull { it.tag.id == place.id }?.let { OpenPlace.OfTag(it.tag) }
                }
        }

        private class Offer(
            val message: LibraryMessage,
            val undo: Undo?,
        )

        private companion object {
            const val PAGE = 100
            const val STOP_TIMEOUT_MS = 5_000L
            const val TYPING_MS = 150L
        }
    }

private fun LibraryBrowser.at(
    look: Look,
    limit: Int,
): Flow<List<SavedItem>> =
    when {
        look.place != Place.All -> items(look.place, limit = limit)
        look.search.isBlank() -> items(Place.All, look.kind, limit)
        else -> search(look.search, look.kind, limit)
    }

/** Where Back leads from an open folder or tag. */
private fun outOf(place: OpenPlace?): Place =
    (place as? OpenPlace.OfFolder)?.folder?.parent?.let { Place.InFolder(it.id) } ?: Place.All

private suspend fun OrganiseRepository.rename(
    place: OpenPlace,
    name: String,
): Boolean =
    when (place) {
        is OpenPlace.OfFolder -> renameFolder(place.folder.id, name) !is NameResult.Failed
        is OpenPlace.OfTag -> renameTag(place.tag.id, name) !is NameResult.Failed
        OpenPlace.Unsorted -> true
    }

private suspend fun OrganiseRepository.delete(place: OpenPlace): Boolean =
    when (place) {
        is OpenPlace.OfFolder -> deleteFolder(place.folder.id)
        is OpenPlace.OfTag -> deleteTag(place.tag.id)
        OpenPlace.Unsorted -> true
    }
