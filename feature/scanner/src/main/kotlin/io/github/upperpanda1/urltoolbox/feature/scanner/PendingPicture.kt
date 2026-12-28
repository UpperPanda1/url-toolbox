package io.github.upperpanda1.urltoolbox.feature.scanner

import android.net.Uri
import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * A picture another app shared, on its way to the Scan screen, which takes it once. One for each window, like the
 * texts on their way to Check.
 */
@ActivityRetainedScoped
class PendingPicture
    @Inject
    constructor() {
        private val pending = MutableStateFlow<Uri?>(null)

        val picture: StateFlow<Uri?> = pending.asStateFlow()

        fun offer(picture: Uri) {
            pending.value = picture
        }

        /** False when it was taken already, or another one came after it. */
        fun take(picture: Uri): Boolean = pending.compareAndSet(picture, null)
    }
