package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException
import java.util.Base64

sealed interface StoredKey {
    data class Readable(
        val key: ApiKey,
    ) : StoredKey

    /** There is one, but the phone can't open it any more: its own key is gone, after a repair for example. */
    data object Unreadable : StoredKey

    data object None : StoredKey
}

/**
 * The person's own keys for services, each sealed by [box] (M5b plan, Task 1). The file is left out of every backup
 * (`data_extraction_rules.xml`, `backup_rules.xml`); its name is checked by `scripts/test_backup_rules.py`.
 */
class ApiKeyStore(
    private val store: DataStore<Preferences>,
    private val box: SecretBox,
) {
    private val data: Flow<Preferences> = store.lookingAgain(meanwhile = emptyPreferences())

    /** Who has a key here, without opening any. Tells again after every change, also when a key was only replaced. */
    val saved: Flow<Set<KeyOwner>> = data.map { prefs -> KeyOwner.entries.filter { it.entry() in prefs }.toSet() }

    /**
     * Whether [owner] has a key here. Tells again after every change of that key, also when it was only replaced, and
     * after no other: the same key never looks the same twice once it is sealed.
     */
    fun has(owner: KeyOwner): Flow<Boolean> = data.map { it[owner.entry()] }.distinctUntilChanged().map { it != null }

    suspend fun read(owner: KeyOwner): StoredKey {
        val written = data.first()[owner.entry()] ?: return StoredKey.None
        val key = bytes(written)?.let { box.open(it, owner.name) }?.let { ApiKey.of(it.decodeToString()) }
        return if (key == null) StoredKey.Unreadable else StoredKey.Readable(key)
    }

    /** False when the phone couldn't; whatever was there before still is. */
    suspend fun save(
        owner: KeyOwner,
        key: ApiKey,
    ): Boolean =
        change {
            it[owner.entry()] =
                Base64.getEncoder().encodeToString(box.seal(key.secret.encodeToByteArray(), owner.name))
        }

    suspend fun remove(owner: KeyOwner): Boolean = change { it -= owner.entry() }

    private suspend fun change(edit: suspend (MutablePreferences) -> Unit): Boolean =
        try {
            store.edit(edit)
            true
        } catch (_: IOException) {
            false
        }

    private fun bytes(written: String): ByteArray? =
        try {
            Base64.getDecoder().decode(written)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun KeyOwner.entry() = stringPreferencesKey(name)

    companion object {
        /** Below the app's files. */
        const val FILE = "datastore/api_keys.preferences_pb"

        /** The keys in [file]. A damaged one is replaced by an empty one: its keys can't be read anyway. */
        fun of(
            box: SecretBox,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            file: () -> File,
        ): ApiKeyStore =
            ApiKeyStore(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    scope = scope,
                    produceFile = file,
                ),
                box,
            )
    }
}
