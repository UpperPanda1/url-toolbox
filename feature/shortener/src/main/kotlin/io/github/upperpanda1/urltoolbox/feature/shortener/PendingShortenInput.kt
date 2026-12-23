package io.github.upperpanda1.urltoolbox.feature.shortener

import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * A link on its way from a result's "Shorten" to the Make tab. It is used exactly as the result showed it, so a part
 * that was put back there stays. Taken once, like Check's own hand-over, and never shared between two windows.
 */
@ActivityRetainedScoped
class PendingShortenInput
    @Inject
    constructor() {
        private val pending = MutableStateFlow<String?>(null)

        val link: StateFlow<String?> = pending.asStateFlow()

        fun offer(link: String) {
            pending.value = link
        }

        /** Takes [link] if it is still the one waiting. */
        fun take(link: String): Boolean = pending.compareAndSet(link, null)
    }
