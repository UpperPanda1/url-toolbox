package io.github.upperpanda1.urltoolbox.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.LibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import io.github.upperpanda1.urltoolbox.feature.library.organise.isKept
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
        organise: OrganiseRepository,
        settings: SettingsRepository,
        private val openSaved: OpenSavedItem,
        private val inDays: ItemsInDays,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val changes = LibraryChanges(library, organise, viewModelScope)
        private val look = MutableStateFlow(savedState.savedLook())
        private val limit = MutableStateFlow(PAGE)
        private val selected = MutableStateFlow<Set<Long>>(emptySet())
        private val open = MutableStateFlow<OpenItem?>(null)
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
            ) { folders, unsorted, tags, kinds, retention -> Shelves(folders, unsorted, tags, kinds, retention.days) }

        private val list: Flow<LibraryUiState> =
            combine(looking, listing, shelves) { look, listing, shelves ->
                val opened = shelves.opened(look.place)
                // Never the items of another place, not even until this one's are there.
                val known = listing.look.isLike(look) && (look.place == Place.All || opened != null)
                LibraryUiState(
                    ready = true,
                    nothingYet = shelves.kinds.isEmpty() && shelves.folders.isEmpty() && shelves.tags.isEmpty(),
                    word = look.word,
                    opened = opened,
                    days = listing.days.takeIf { known },
                    typed = look.typed,
                    answers = listing.look.search,
                    kind = look.kind,
                    kinds = shelves.kinds,
                    folders = shelves.folders,
                    unsorted = shelves.unsorted,
                    tags = shelves.tags,
                    keepDays = shelves.keepDays,
                )
            }

        val uiState: StateFlow<LibraryUiState> =
            combine(list, selected, open, changes.message) { list, selected, open, message ->
                list.copy(selected = list.stillThere(selected), open = open, message = message)
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                with(look.value) { LibraryUiState(word = word, typed = typed) },
            )

        fun onEvent(event: LibraryEvent) {
            val state = uiState.value
            when (event) {
                is LibraryEvent.WordChosen -> lookAt(look.value.copy(word = event.word, place = Place.All))
                is LibraryEvent.Typed -> lookAt(look.value.copy(typed = event.text))
                is LibraryEvent.KindChosen -> lookAt(look.value.copy(kind = event.kind))
                is LibraryEvent.PlaceOpened -> lookAt(look.value.copy(place = event.place))
                LibraryEvent.PlaceLeft -> lookAt(look.value.copy(place = outOf(state.opened)))
                is LibraryEvent.NewFolder ->
                    changes.change {
                        createFolder(event.name, event.parentId) !=
                            NameResult.Failed
                    }
                is LibraryEvent.Rename -> state.opened?.let { changes.change { rename(it, event.name) } }
                LibraryEvent.DeletePlace -> state.opened?.let(::deletePlace)
                is LibraryEvent.Open -> show(event.item)
                LibraryEvent.SheetClosed -> close()
                is LibraryEvent.Delete -> {
                    close()
                    changes.delete(setOf(event.id))
                }
                is SelectionEvent -> onSelection(event, state)
                LibraryEvent.ListTooLong -> changes.sayListTooLong()
                LibraryEvent.Undo -> changes.undo()
                LibraryEvent.MessageGone -> changes.forget()
                LibraryEvent.MoreNeeded -> limit.update { if (loaded >= it) it + PAGE else it }
            }
        }

        /** Whatever is done with the selected items ends the selection. */
        private fun onSelection(
            event: SelectionEvent,
            state: LibraryUiState,
        ) {
            val ids = state.selected
            if (event is LibraryEvent.Toggled) {
                selected.update { now -> if (event.id in now) now - event.id else now + event.id }
                return
            }
            selected.value = emptySet()
            if (ids.isEmpty()) return
            when (event) {
                is LibraryEvent.Toggled, LibraryEvent.SelectionEnded -> Unit
                LibraryEvent.DeleteSelected -> changes.delete(ids)
                is LibraryEvent.MoveSelected -> {
                    val goes = if (event.folderId == null) state.daysLeftOnce { it.copy(folder = null) } else null
                    changes.move(ids, event.folderId, state.nameOf(event.folderId), goes)
                }
                is LibraryEvent.MoveSelectedToNew -> changes.moveToNew(ids, event.name)
                is LibraryEvent.TagSelected -> {
                    val stays = event.add.isNotEmpty()
                    val goes =
                        if (stays) {
                            null
                        } else {
                            state.daysLeftOnce {
                                it.copy(
                                    tags =
                                        it.tags.filter { tag ->
                                            tag.id !in
                                                event.remove
                                        },
                                )
                            }
                        }
                    changes.tag(ids, event, goes)
                }
            }
        }

        private fun lookAt(next: Look) {
            selected.value = emptySet()
            limit.value = PAGE
            look.value = next
            savedState.save(next)
        }

        /** Out of it first, so that nobody sees a folder that is gone. */
        private fun deletePlace(place: OpenPlace) {
            lookAt(look.value.copy(place = outOf(place)))
            changes.change { delete(place) }
        }

        private fun show(item: SavedItem) {
            opening?.cancel()
            opening = viewModelScope.launch { open.value = openSaved(item) }
        }

        private fun close() {
            opening?.cancel()
            open.value = null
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

/** Without the items that were deleted or moved away meanwhile. */
private fun LibraryUiState.stillThere(selected: Set<Long>): Set<Long> =
    if (selected.isEmpty()) selected else copy(selected = selected).selectedItems.map { it.id }.toSet()

private fun LibraryUiState.nameOf(folderId: Long?): String? =
    folders.map { it.folder }.firstOrNull { it.id == folderId }?.name

/** After how many days selected scans go that are kept now and wouldn't be after [change]; null when there are none. */
private fun LibraryUiState.daysLeftOnce(change: (SavedItem) -> SavedItem): Int? =
    keepDays?.takeIf { selectedItems.any { it.isKept && !change(it).isKept } }
