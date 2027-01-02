package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.SiteRegister
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * How old sites are, asked at their registers and only when told to (ui-build-plan.md §16). An answer is about a site
 * and not about a link, so it is kept by site as long as the screen is there: another page of it, or the way back from
 * a trace, needs no second question.
 */
class LinkAge
    @Inject
    constructor(
        private val register: SiteRegister,
    ) {
        private val answers = MutableStateFlow(emptyMap<String, AgeAnswer>())
        private val asking = MutableStateFlow<String?>(null)
        private var job: Job? = null

        /** Follows the site [onCard], to know whom to ask about it. */
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        fun state(onCard: Flow<String?>): Flow<AgeUi> =
            combine(
                onCard.distinctUntilChanged().mapLatest { site -> site to site?.let { register.hostFor(it) } },
                asking,
                answers,
            ) { (site, host), asking, answers -> AgeUi(site, host, asking, answers) }

        /** Asks about [site], the one that the key named. A second tap while that question is open does nothing. */
        fun ask(
            scope: CoroutineScope,
            site: String,
        ) {
            if (asking.value == site) return
            job?.cancel()
            asking.value = site
            job =
                scope.launch {
                    val answer = register.ask(site)
                    answers.update { it + (site to answer) }
                    asking.value = null
                }
        }

        /** Stops asking. What was known before is there again. */
        fun cancel() {
            job?.cancel()
            asking.value = null
        }
    }

/**
 * @property site the one that [host] could be asked about.
 * @property host null when there is no register to ask.
 * @property asking the site of the open question.
 * @property answers what the registers said, by site.
 */
data class AgeUi(
    val site: String? = null,
    val host: String? = null,
    val asking: String? = null,
    val answers: Map<String, AgeAnswer> = emptyMap(),
) {
    /** What the card says about [site]; null for no card, also until it is known whom to ask. */
    fun about(site: String?): SiteAge? =
        host?.takeIf { site != null && site == this.site }?.let {
            SiteAge(site.orEmpty(), it, asking == site, answers[site])
        }
}

/** The card "Age of the site". */
data class SiteAge(
    val site: String,
    val host: String,
    val asking: Boolean = false,
    val answer: AgeAnswer? = null,
)

/**
 * The site whose age says something about this link: that of the page a [trace] reached, or else the link's own. Null
 * for a short link that leads to nobody knows where, for addresses made of numbers, in the home network, and for what
 * isn't a web link.
 */
internal fun UrlInspection.siteToAskAbout(trace: TraceAssessment?): String? {
    val page = trace?.takeIf { it.destination != null }?.hopInspections?.lastOrNull() ?: this
    return page.registrableDomain.takeIf { page.findings.none { it.kind in SAYS_NOTHING } }
}

private val SAYS_NOTHING = setOf(FindingKind.KNOWN_SHORTENER, FindingKind.PRIVATE_ADDRESS)
