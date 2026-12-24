package io.github.upperpanda1.urltoolbox.feature.generator

import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * A text on its way from a result's "Make QR code" to the Make tab: a link as its card showed it, any other code as
 * it was scanned. Taken once, like the shortener's hand-over, and never shared between two windows.
 */
@ActivityRetainedScoped
class PendingCodeInput
    @Inject
    constructor() {
        private val pending = MutableStateFlow<String?>(null)

        val text: StateFlow<String?> = pending.asStateFlow()

        fun offer(text: String) {
            pending.value = text
        }

        /** Takes [text] if it is still the one waiting. */
        fun take(text: String): Boolean = pending.compareAndSet(text, null)
    }
