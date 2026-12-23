package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** @property clearable how many scans Clear history would delete. */
data class SettingsUiState(
    val saveScans: Boolean = true,
    val retention: HistoryRetention = HistoryRetention.FOREVER,
    val clearable: Int = 0,
    val dynamicColor: Boolean = true,
)

sealed interface SettingsEvent {
    data class SaveScans(
        val on: Boolean,
    ) : SettingsEvent

    data class Retention(
        val value: HistoryRetention,
    ) : SettingsEvent

    /** The reader confirmed the question. */
    data object ClearHistory : SettingsEvent

    data class DynamicColor(
        val on: Boolean,
    ) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val library: LibraryRepository,
    ) : ViewModel() {
        /** Null until the settings are read, so no switch shows a value it doesn't have. */
        val uiState: StateFlow<SettingsUiState?> =
            combine(
                settings.saveScans,
                settings.historyRetention,
                library.historySize(),
                settings.dynamicColor,
                ::SettingsUiState,
            ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        fun onEvent(event: SettingsEvent) {
            viewModelScope.launch {
                when (event) {
                    is SettingsEvent.SaveScans -> settings.setSaveScans(event.on)
                    is SettingsEvent.Retention -> settings.setHistoryRetention(event.value)
                    SettingsEvent.ClearHistory -> library.clearHistory()
                    is SettingsEvent.DynamicColor -> settings.setDynamicColor(event.on)
                }
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
