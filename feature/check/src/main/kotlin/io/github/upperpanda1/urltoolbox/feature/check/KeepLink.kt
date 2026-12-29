package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.data.KeptLinkRepository
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The link the card shows, as Open, Copy and Share use it, with what the card says about it. */
data class JudgedLink(
    val link: String,
    val verdict: Verdict,
)

/**
 * Whether the link on the card is in the Library.
 *
 * @property link the one this is about; null before that is known.
 * @property itemId its item there, or null.
 * @property failed the phone couldn't store it, and the reader hasn't been told yet.
 */
data class KeptState(
    val link: String? = null,
    val itemId: Long? = null,
    val failed: Boolean = false,
)

/** The closing line of the Check screen (ui-build-plan.md §15): saves a link only when told to. */
class KeepLink
    @Inject
    constructor(
        private val links: KeptLinkRepository,
    ) {
        private val failed = MutableStateFlow(false)
        private var job: Job? = null

        /** Follows [onCard] and the Library. What gets worse on the card gets worse on a kept link, too. */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun state(onCard: Flow<JudgedLink?>): Flow<KeptState> {
            val item =
                onCard
                    .distinctUntilChanged()
                    .flatMapLatest { card ->
                        if (card == null) return@flatMapLatest flowOf(KeptState())
                        links
                            .saved(card.link)
                            .onEach { if (it != null && card.verdict >= Verdict.CAUTION) links.warn(card) }
                            .map { KeptState(card.link, it) }
                    }.onStart { emit(KeptState()) }
            return combine(item, failed) { state, failed -> state.copy(failed = failed) }
        }

        private suspend fun KeptLinkRepository.warn(card: JudgedLink) = warn(card.link, card.verdict)

        /** A second tap while the first is being stored does nothing. */
        fun keep(
            scope: CoroutineScope,
            card: JudgedLink,
        ) {
            if (job?.isActive == true) return
            job = scope.launch { failed.value = links.keep(card.link, card.verdict) == null }
        }

        fun failureShown() {
            failed.value = false
        }
    }
