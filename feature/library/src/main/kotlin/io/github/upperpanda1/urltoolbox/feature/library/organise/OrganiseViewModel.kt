package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What the Organise card shows (ui-build-plan.md §9.3).
 *
 * @property goesAfterDays when a scan that nothing keeps is deleted; null when it is kept, or Keep scans is Forever.
 * @property failed the last change couldn't be stored.
 */
data class OrganiseState(
    val item: SavedItem,
    val folders: List<FolderInfo> = emptyList(),
    val tags: List<TagInfo> = emptyList(),
    val goesAfterDays: Int? = null,
    val failed: Boolean = false,
)

sealed interface OrganiseEvent {
    data class Label(
        val title: String,
        val color: LabelColor?,
    ) : OrganiseEvent

    /** @property folderId null for no folder. */
    data class Move(
        val folderId: Long?,
    ) : OrganiseEvent

    data class MoveToNew(
        val name: String,
    ) : OrganiseEvent

    data class ChangeTags(
        val add: List<String>,
        val remove: Set<Long>,
    ) : OrganiseEvent
}

/** One saved item's label, folder and tags. Of its own, so that the scanner's result can show the card as well. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OrganiseViewModel
    @Inject
    constructor(
        private val organise: OrganiseRepository,
        settings: SettingsRepository,
    ) : ViewModel() {
        private val shown = MutableStateFlow<Long?>(null)
        private val failed = MutableStateFlow(false)

        /** Null while there is nothing to show: no item yet, or it was deleted. */
        val uiState: StateFlow<OrganiseState?> =
            shown
                .flatMapLatest { id ->
                    if (id == null) {
                        flowOf(null)
                    } else {
                        combine(
                            organise.item(id),
                            organise.folders,
                            organise.tags,
                            settings.historyRetention,
                            failed,
                        ) { item, folders, tags, retention, failed ->
                            item?.let { OrganiseState(it, folders, tags, it.goesAfter(retention), failed) }
                        }
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        /** Until the item is read, the state is still that of the one before: compare its id. */
        fun show(itemId: Long) {
            if (shown.value != itemId) failed.value = false
            shown.value = itemId
        }

        fun onEvent(event: OrganiseEvent) {
            val id = shown.value ?: return
            viewModelScope.launch {
                val done =
                    when (event) {
                        is OrganiseEvent.Label -> organise.setLabel(id, event.title, event.color)
                        is OrganiseEvent.Move -> organise.move(setOf(id), event.folderId) != null
                        is OrganiseEvent.MoveToNew -> organise.moveToNew(setOf(id), event.name) != null
                        is OrganiseEvent.ChangeTags -> organise.changeTags(setOf(id), event.add, event.remove) != null
                    }
                failed.value = !done
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }

/** Makes a folder and puts the items in it. */
internal suspend fun OrganiseRepository.moveToNew(
    ids: Set<Long>,
    name: String,
) = (createFolder(name) as? NameResult.Done)?.let { move(ids, it.id) }

/** The rule of `LibraryItemDao.deleteUnkept`, for one item. */
private fun SavedItem.goesAfter(retention: HistoryRetention): Int? {
    val kept = title != null || labelColor != null || folder != null || tags.isNotEmpty()
    return if (kind == ItemKind.SCAN && !kept) retention.days else null
}
