package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.File
import java.io.IOException

/** The app's settings. Holds no secrets: API keys have their own store ([ApiKeyStore]). */
class SettingsRepository(
    private val store: DataStore<Preferences>,
) {
    /**
     * The app reads some settings before it shows anything, so while they can't be read it goes by [UNREADABLE], and
     * looks again now and then.
     */
    private val data: Flow<Preferences> =
        store.data.retryWhen { cause, _ ->
            (cause is IOException).also {
                if (it) {
                    emit(UNREADABLE)
                    delay(LOOK_AGAIN_MS)
                }
            }
        }

    /** True once the reader has seen the one-time note before tracing (ui-build-plan.md §4.4). */
    val tracerNoteSeen: Flow<Boolean> = data.map { it[TRACER_NOTE_SEEN] ?: false }

    suspend fun markTracerNoteSeen() {
        keep { it[TRACER_NOTE_SEEN] = true }
    }

    /** "Save scans automatically", on by default (Q8). */
    val saveScans: Flow<Boolean> = data.map { it[SAVE_SCANS] ?: true }

    suspend fun setSaveScans(save: Boolean) {
        keep { it[SAVE_SCANS] = save }
    }

    /** "Keep history for", forever by default (Q8). A value this version doesn't know reads as forever. */
    val historyRetention: Flow<HistoryRetention> =
        data.map { prefs ->
            HistoryRetention.entries.firstOrNull { it.name == prefs[HISTORY_RETENTION] } ?: HistoryRetention.FOREVER
        }

    suspend fun setHistoryRetention(retention: HistoryRetention) {
        keep { it[HISTORY_RETENTION] = retention.name }
    }

    /** "Use my wallpaper's colours", on by default; it has an effect on Android 12 and later. */
    val dynamicColor: Flow<Boolean> = data.map { it[DYNAMIC_COLOR] ?: true }

    suspend fun setDynamicColor(on: Boolean) {
        keep { it[DYNAMIC_COLOR] = on }
    }

    /** The service used last, spoo.me at first (ADR-0006). A value this version doesn't know reads as spoo.me. */
    val shortener: Flow<ShortenerId> =
        data.map { prefs ->
            ShortenerId.entries.firstOrNull { it.name == prefs[SHORTENER] } ?: ShortenerId.SPOO_ME
        }

    suspend fun setShortener(service: ShortenerId) {
        keep { it[SHORTENER] = service.name }
    }

    /** True once the reader has seen the one-time note on what short links are (ui-build-plan.md §6.4). */
    val shortenNoteSeen: Flow<Boolean> = data.map { it[SHORTEN_NOTE_SEEN] ?: false }

    suspend fun markShortenNoteSeen() {
        keep { it[SHORTEN_NOTE_SEEN] = true }
    }

    /** The look a QR code got last, Classic at first. A value this version doesn't know reads as Classic. */
    val look: Flow<QrLook> =
        data.map { prefs -> QrLook.entries.firstOrNull { it.name == prefs[LOOK] } ?: QrLook.CLASSIC }

    suspend fun setLook(look: QrLook) {
        keep { it[LOOK] = look.name }
    }

    /** A setting that can't be stored, on a full phone say, is not kept; that is no reason for the app to stop. */
    private suspend fun keep(change: (MutablePreferences) -> Unit) {
        try {
            store.edit(change)
        } catch (_: IOException) {
            // The screens show what is stored, so the reader sees that it didn't change.
        }
    }

    companion object {
        /** The defaults, but nothing is kept that the person may have asked not to keep. */
        private val UNREADABLE get() = preferencesOf(SAVE_SCANS to false)
        private const val LOOK_AGAIN_MS = 2_000L

        /** The settings in [file]. A damaged one is replaced, so it only costs the choices in it. */
        fun of(
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            file: () -> File,
        ): SettingsRepository =
            SettingsRepository(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { UNREADABLE },
                    scope = scope,
                    produceFile = file,
                ),
            )

        private val TRACER_NOTE_SEEN = booleanPreferencesKey("tracer_note_seen")
        private val SAVE_SCANS = booleanPreferencesKey("save_scans")
        private val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val SHORTENER = stringPreferencesKey("shortener")
        private val LOOK = stringPreferencesKey("qr_look")
        private val SHORTEN_NOTE_SEEN = booleanPreferencesKey("shorten_note_seen")
        private val HISTORY_RETENTION = stringPreferencesKey("history_retention")
    }
}
