package io.github.upperpanda1.urltoolbox.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.LibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.data.Undo
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

/**
 * Everything saved, newest first. The database is only watched while the tab is on screen, which also names the days
 * anew each time: a list left open overnight must not call yesterday today.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        private val library: LibraryBrowser,
        private val read: ReadCode,
        private val clock: Clock,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val limit = MutableStateFlow(PAGE)
        private val open = MutableStateFlow<OpenItem?>(null)
        private val deleted = MutableStateFlow<Deleted?>(null)
        private var opening: Job? = null

        /** How many items the list holds, to tell whether there may be more. */
        @Volatile
        private var loaded = 0

        private val days =
            limit
                .flatMapLatest { library.items(Place.All, limit = it) }
                .onEach { loaded = it.size }
                .map { historyDays(it, clock.instant(), ZoneId.systemDefault()) }
                .flowOn(dispatcher)

        val uiState: StateFlow<LibraryUiState> =
            combine(days, open, deleted) { days, open, deleted -> LibraryUiState(days, open, deleted?.id) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LibraryUiState())

        fun onEvent(event: LibraryEvent) {
            when (event) {
                is LibraryEvent.Open -> show(event.item)
                LibraryEvent.SheetClosed -> close()
                is LibraryEvent.Delete -> delete(event.id)
                LibraryEvent.UndoDelete -> undo()
                LibraryEvent.DeleteSettled -> deleted.value = null
                LibraryEvent.MoreNeeded -> limit.update { if (loaded >= it) it + PAGE else it }
            }
        }

        /**
         * Checked again with today's rules, and not counted as a scan. For a short link the person made, that is the
         * link it goes to: about the short link itself there is nothing to find out.
         */
        private fun show(item: SavedItem) {
            opening?.cancel()
            opening =
                viewModelScope.launch {
                    val reading = read(item.longUrl ?: item.content, item.format)
                    open.value = OpenItem(item, reading, madeCode(item, reading))
                }
        }

        private suspend fun madeCode(
            item: SavedItem,
            reading: CodeReading,
        ): MadeCode? {
            if (item.kind != ItemKind.GENERATED) return null
            return withContext(dispatcher) { MadeCode.of(item.content, reading.payload, reading.inspection) }
        }

        private fun close() {
            opening?.cancel()
            open.value = null
        }

        private fun delete(id: Long) {
            close()
            viewModelScope.launch { library.delete(setOf(id))?.let { deleted.value = Deleted(id, it) } }
        }

        private fun undo() {
            val last = deleted.value ?: return
            deleted.value = null
            viewModelScope.launch { last.undo.undo() }
        }

        private class Deleted(
            val id: Long,
            val undo: Undo,
        )

        private companion object {
            const val PAGE = 100
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
