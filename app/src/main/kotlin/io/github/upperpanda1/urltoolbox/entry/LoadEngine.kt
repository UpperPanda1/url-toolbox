package io.github.upperpanda1.urltoolbox.entry

import dagger.Lazy
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Gets the link engine ready while the person is still aiming the camera or finding the link. Without it, the first check
 * after a start waits for the rules, the brands and the list of domain endings (M7a plan, F11). Nothing is loaded twice:
 * the app has one engine, and who asks for it meanwhile waits for this.
 */
class LoadEngine
    @Inject
    constructor(
        private val engine: Lazy<UrlInspector>,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        suspend operator fun invoke() {
            // A check of its own, because some lists and patterns are only read by the first one.
            withContext(dispatcher) { engine.get().inspectUrl(ANY_LINK) }
        }

        private companion object {
            const val ANY_LINK = "https://www.example.com/?utm_source=x"
        }
    }
