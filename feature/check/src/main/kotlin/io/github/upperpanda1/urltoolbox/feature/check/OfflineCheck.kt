package io.github.upperpanda1.urltoolbox.feature.check

import dagger.Lazy
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What was typed or handed over. [oneLink]: it is one link, not a message that may hold several. */
internal data class Input(
    val text: String,
    val oneLink: Boolean,
)

/** Everything a check depends on. */
internal data class Request(
    val input: Input,
    val keep: Set<String>,
    val selected: Int,
)

/**
 * The engine, always on [dispatcher]. It is a [Lazy] first touched there: building it loads the bundled rules, which
 * shouldn't happen on the main thread when the screen opens.
 */
class OfflineCheck
    @Inject
    constructor(
        private val inspector: Lazy<UrlInspector>,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        internal suspend fun check(request: Request): CheckResult =
            if (request.input.text.isBlank()) {
                CheckResult.Empty
            } else {
                withContext(dispatcher) {
                    val links = links(request)
                    if (links.isEmpty()) {
                        CheckResult.NoLink
                    } else {
                        CheckResult.Checked(
                            links,
                            request.selected.coerceAtMost(links.lastIndex),
                            partial = !UrlInspector.readsAllOf(request.input.text),
                        )
                    }
                }
            }

        private fun links(request: Request): List<UrlInspection> {
            val text = request.input.text
            return if (request.input.oneLink) {
                listOf(inspector.get().inspectUrl(text, request.keep)).filter { it.url != null }
            } else {
                inspector.get().inspectAll(text, request.keep)
            }
        }

        internal suspend fun onTheWay(hop: Hop): HopOnTheWay =
            withContext(dispatcher) { HopOnTheWay(hop, inspector.get().inspectUrl(hop.url).registrableDomain) }

        internal suspend fun assess(trace: TraceResult): TraceAssessment =
            withContext(dispatcher) { trace.assess(inspector.get()) }
    }
