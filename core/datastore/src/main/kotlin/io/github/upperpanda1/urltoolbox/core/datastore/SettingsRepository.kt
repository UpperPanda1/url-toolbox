package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The app's settings. Holds no secrets: API keys get their own encrypted store in M5. */
class SettingsRepository(
    private val store: DataStore<Preferences>,
) {
    /** True once the reader has seen the one-time note before tracing (ui-build-plan.md §4.4). */
    val tracerNoteSeen: Flow<Boolean> = store.data.map { it[TRACER_NOTE_SEEN] ?: false }

    suspend fun markTracerNoteSeen() {
        store.edit { it[TRACER_NOTE_SEEN] = true }
    }

    private companion object {
        val TRACER_NOTE_SEEN = booleanPreferencesKey("tracer_note_seen")
    }
}
