package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

private const val LOOK_AGAIN_MS = 2_000L

/** What is stored; while it can't be read, [meanwhile], and a look again now and then. */
internal fun DataStore<Preferences>.lookingAgain(meanwhile: Preferences): Flow<Preferences> =
    data.retryWhen { cause, _ ->
        (cause is IOException).also {
            if (it) {
                emit(meanwhile)
                delay(LOOK_AGAIN_MS)
            }
        }
    }
