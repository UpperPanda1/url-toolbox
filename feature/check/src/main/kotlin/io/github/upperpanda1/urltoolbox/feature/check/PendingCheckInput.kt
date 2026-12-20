package io.github.upperpanda1.urltoolbox.feature.check

import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Text that another app shared, waiting for the Check screen. The activity offers it when an intent
 * arrives; the screen takes it once, so a rotation doesn't check it again (M1b plan, decisions).
 * Scoped to the activity's retained component, so a second window (multi-window, a new task) gets its
 * own and one window's shared text never lands in another's Check screen.
 */
@ActivityRetainedScoped
class PendingCheckInput
    @Inject
    constructor() {
        private val pending = MutableStateFlow<String?>(null)

        val text: StateFlow<String?> = pending.asStateFlow()

        fun offer(text: String) {
            pending.value = text
        }

        /** Takes [text] if it is still the one waiting; false when someone else took it first. */
        fun take(text: String): Boolean = pending.compareAndSet(text, null)
    }
