package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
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

    /** "Save scans automatically", on by default (Q8). */
    val saveScans: Flow<Boolean> = store.data.map { it[SAVE_SCANS] ?: true }

    suspend fun setSaveScans(save: Boolean) {
        store.edit { it[SAVE_SCANS] = save }
    }

    /** "Keep history for", forever by default (Q8). A value this version doesn't know reads as forever. */
    val historyRetention: Flow<HistoryRetention> =
        store.data.map { prefs ->
            HistoryRetention.entries.firstOrNull { it.name == prefs[HISTORY_RETENTION] } ?: HistoryRetention.FOREVER
        }

    suspend fun setHistoryRetention(retention: HistoryRetention) {
        store.edit { it[HISTORY_RETENTION] = retention.name }
    }

    /** "Use my wallpaper's colours", on by default; it has an effect on Android 12 and later. */
    val dynamicColor: Flow<Boolean> = store.data.map { it[DYNAMIC_COLOR] ?: true }

    suspend fun setDynamicColor(on: Boolean) {
        store.edit { it[DYNAMIC_COLOR] = on }
    }

    private companion object {
        val TRACER_NOTE_SEEN = booleanPreferencesKey("tracer_note_seen")
        val SAVE_SCANS = booleanPreferencesKey("save_scans")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val HISTORY_RETENTION = stringPreferencesKey("history_retention")
    }
}
