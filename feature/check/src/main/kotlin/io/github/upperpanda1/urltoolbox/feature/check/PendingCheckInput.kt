package io.github.upperpanda1.urltoolbox.feature.check

import dagger.hilt.android.scopes.ActivityRetainedScoped
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Text on its way to the Check screen: shared by another app, or handed over by a scan's result. The activity
 * offers it; the screen takes it once, so a rotation doesn't check it again (M1b plan, decisions).
 * Scoped to the activity's retained component, so a second window (multi-window, a new task) gets its
 * own and one window's text never lands in another's Check screen.
 */
@ActivityRetainedScoped
class PendingCheckInput
    @Inject
    constructor() {
        private val pending = MutableStateFlow<ToCheck?>(null)

        val text: StateFlow<ToCheck?> = pending.asStateFlow()

        fun offer(text: ToCheck) {
            pending.value = text
        }

        /** Takes [text] if it is still the one waiting; false when someone else took it first. */
        fun take(text: ToCheck): Boolean = pending.compareAndSet(text, null)
    }
