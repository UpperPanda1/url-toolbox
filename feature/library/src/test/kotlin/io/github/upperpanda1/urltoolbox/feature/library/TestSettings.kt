package io.github.upperpanda1.urltoolbox.feature.library

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Settings that are kept in memory only. */
fun settingsInMemory(): SettingsRepository =
    SettingsRepository(
        object : DataStore<Preferences> {
            private val stored = MutableStateFlow(emptyPreferences())
            override val data: Flow<Preferences> = stored

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                transform(stored.value).also { stored.value = it }
        },
    )
