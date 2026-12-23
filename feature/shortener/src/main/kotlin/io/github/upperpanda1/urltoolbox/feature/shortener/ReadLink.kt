package io.github.upperpanda1.urltoolbox.feature.shortener

import dagger.Lazy
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Finds and checks the link to shorten, offline. The engine is a [Lazy] first touched on [dispatcher], because
 * building it loads the bundled rules.
 */
class ReadLink
    @Inject
    constructor(
        private val inspector: Lazy<UrlInspector>,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        /**
         * @param asShown [text] is one link from a result, used exactly as shown there and not cleaned again.
         * @param keep the removed parts the reader put back.
         */
        suspend operator fun invoke(
            text: String,
            asShown: Boolean,
            keep: Set<String>,
        ): LinkToShorten {
            if (text.isBlank()) return LinkToShorten.Nothing
            return withContext(dispatcher) {
                val engine = inspector.get()
                if (asShown) {
                    val removed = engine.inspectUrl(text).removedParams
                    val asItIs = engine.inspectUrl(text, keep = removed.map { it.name }.toSet())
                    if (asItIs.url == null) LinkToShorten.NoLink else LinkToShorten.Found(asItIs)
                } else {
                    firstLinkIn(text, engine.inspectAll(text, keep))
                }
            }
        }
    }
