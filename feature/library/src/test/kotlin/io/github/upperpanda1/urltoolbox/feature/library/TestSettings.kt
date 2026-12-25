package io.github.upperpanda1.urltoolbox.feature.library

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Clock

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

/** What the Library's view model stands on, all of it in memory. */
class LibraryParts(
    private val library: FakeLibrary,
    private val organise: OrganiseRepository = FakeOrganise(library),
    private val settings: SettingsRepository = settingsInMemory(),
    private val clock: Clock = Clock.systemUTC(),
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val inspector: () -> UrlInspector = { error("no link in these tests") },
) {
    fun viewModel(dispatcher: CoroutineDispatcher = Dispatchers.Default) =
        LibraryViewModel(
            library,
            organise,
            settings,
            OpenSavedItem(ReadCode(inspector, dispatcher), dispatcher),
            ItemsInDays(clock, dispatcher),
            savedState,
        )
}
