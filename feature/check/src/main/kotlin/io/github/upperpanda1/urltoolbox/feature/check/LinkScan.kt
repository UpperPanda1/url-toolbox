package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.data.AskScanners
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * The card VirusTotal: whether there is a key, what was asked about which link, and the rest after too many questions
 * (ui-build-plan.md §11). Asks only when told to, one question at a time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LinkScan
    @Inject
    constructor(
        private val scanners: AskScanners,
        private val keys: ApiKeyStore,
        private val clock: Clock,
    ) {
        private val asked = MutableStateFlow<Asked?>(null)
        private val rest = MutableStateFlow<ScanRest?>(null)

        /** When a question was refused because the key's are used up, with no answer since. */
        private var usedUpAt: Instant? = null
        private var job: Job? = null

        val state: Flow<ScanUi> =
            combine(
                keys.saved.map<Set<KeyOwner>, Boolean?> { KeyOwner.VIRUSTOTAL in it }.onStart { emit(null) },
                asked,
                rest.flatMapLatest(::whileItLasts),
                ::ScanUi,
            )

        /** Asks about [link] in [scope], unless a question is still open. No link, no question. */
        fun ask(
            scope: CoroutineScope,
            scanNow: Boolean,
            link: suspend () -> String?,
        ) {
            if (job?.isActive == true) return
            job =
                scope.launch {
                    val about = link() ?: return@launch
                    val steps = if (scanNow) scanners.haveScanned(about) else scanners.lookUp(about)
                    steps.collect { note(about, it) }
                }
        }

        /** Stops asking. What was known about the link before is there again. */
        fun cancel() {
            job?.cancel()
            asked.value = asked.value?.settled()
        }

        fun clear() {
            job?.cancel()
            asked.value = null
        }

        /** Forgets what isn't about [link]. */
        fun keepOnly(link: String?) {
            if (asked.value != null && asked.value?.link != link) clear()
        }

        /** A new key has questions of its own, and what was wrong with the old one doesn't matter any more. */
        suspend fun followKeys() =
            keys.saved.drop(1).collect { saved ->
                rest.value = null
                usedUpAt = null
                when {
                    KeyOwner.VIRUSTOTAL !in saved -> clear()
                    asked.value?.step?.isAboutKey() == true -> cancel()
                }
            }

        private fun note(
            link: String,
            step: ScanStep,
        ) {
            val known = asked.value?.takeIf { it.link == link }?.report
            val answer = (step as? ScanStep.Answered)?.answer
            if (answer is ScanAnswer.Busy) {
                rest.value = restAfter(answer)
                asked.value = Asked(link, step, known).settled()
                return
            }
            if (answer is ScanAnswer.Report || answer == ScanAnswer.NoReport) usedUpAt = null
            val report =
                when (answer) {
                    is ScanAnswer.Report -> answer.report
                    ScanAnswer.NoReport -> null
                    else -> known
                }
            asked.value = Asked(link, step, report)
        }

        /**
         * VirusTotal doesn't say whether the minute's or the day's questions are used up. A key that is refused again
         * after a minute's rest has none left today.
         */
        private fun restAfter(busy: ScanAnswer.Busy): ScanRest {
            val now = clock.instant()
            val again = busy.usedUp && usedUpAt?.let { now >= it + MINUTE } == true
            if (busy.usedUp && usedUpAt == null) usedUpAt = now
            return if (again) {
                ScanRest(
                    now
                        .atOffset(ZoneOffset.UTC)
                        .truncatedTo(ChronoUnit.DAYS)
                        .plusDays(1)
                        .toInstant(),
                    today = true,
                )
            } else {
                ScanRest(now + MINUTE, today = false)
            }
        }

        /** Looks at the clock now and then instead of waiting once: a wait stands still while the phone sleeps. */
        private fun whileItLasts(rest: ScanRest?): Flow<ScanRest?> =
            flow {
                while (rest != null) {
                    val left = Duration.between(clock.instant(), rest.until)
                    if (left <= Duration.ZERO) break
                    emit(rest)
                    delay(left.toMillis().coerceIn(1, CLOCK_CHECK_MS))
                }
                emit(null)
            }

        private companion object {
            val MINUTE: Duration = Duration.ofMinutes(1)
            const val CLOCK_CHECK_MS = 15_000L
        }
    }

/**
 * What was asked about a link.
 *
 * @property report the newest that is known. It stays while the link is scanned again, and so does its verdict.
 */
data class Asked(
    val link: String,
    val step: ScanStep,
    val report: LinkReport?,
) {
    /** With no question open: what is known, or nothing. */
    fun settled(): Asked? = report?.let { copy(step = ScanStep.Answered(ScanAnswer.Report(it))) }
}

/** @property today the questions of the whole day are used up, not only those of a minute. */
data class ScanRest(
    val until: Instant,
    val today: Boolean,
)

/** @property hasKey null until the keys were read. */
data class ScanUi(
    val hasKey: Boolean? = null,
    val asked: Asked? = null,
    val rest: ScanRest? = null,
) {
    /** The same without what isn't about [link], so that a result never stands beside another link. */
    fun about(link: String): ScanUi = if (asked?.link == link) this else copy(asked = null)
}

private fun ScanStep.isAboutKey() = this == ScanStep.KeyUnreadable || this == ScanStep.Answered(ScanAnswer.KeyRefused)
