package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.data.AskScanners
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.ui.LinkView
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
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
        private val hasKey = MutableStateFlow<Boolean?>(null)
        private val asked = MutableStateFlow<Asked?>(null)
        private val foundReport = MutableStateFlow<LinkReport?>(null)
        private val rest = MutableStateFlow<ScanRest?>(null)

        /** When a question was refused because the key's are used up, with no answer since. */
        private var usedUpAt: Instant? = null
        private var job: Job? = null

        val state: Flow<ScanUi> = combine(hasKey, asked, foundReport, rest.flatMapLatest(::whileItLasts), ::ScanUi)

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

        /** Stops asking. What stood there before the question is there again. */
        fun cancel() {
            job?.cancel()
            asked.value = asked.value?.settled()
        }

        fun clear() {
            job?.cancel()
            asked.value = null
            foundReport.value = null
        }

        /**
         * A trace leads from the link as [found] to [now], and a new one back again. The card is empty then, but a
         * warning about the link as found still counts: a page can look harmless to a tracer and not to a person.
         */
        fun follow(
            now: String?,
            found: String?,
        ) {
            val before = asked.value
            if (before != null && before.link != now) {
                job?.cancel()
                asked.value = null
                if (before.link == found) foundReport.value = before.report?.takeIf { it.flagged > 0 }
            }
            val warning = foundReport.value
            if (now != null && now == found && warning != null) {
                asked.value = Asked(now, warning.asStep(), warning)
                foundReport.value = null
            }
        }

        /** A new key has questions of its own, and what was wrong with the old one doesn't matter any more. */
        suspend fun followKeys() =
            keys.has(KeyOwner.VIRUSTOTAL).collect { has ->
                rest.value = null
                usedUpAt = null
                if (has) {
                    // An open question goes on with the key it began with, which may be gone.
                    cancel()
                    asked.value?.takeIf { it.step.isAboutKey() }?.let { old ->
                        asked.value = old.report?.let { Asked(old.link, it.asStep(), it) }
                    }
                } else {
                    clear()
                }
                hasKey.value = has
            }

        private fun note(
            link: String,
            step: ScanStep,
        ) {
            val before = asked.value?.takeIf { it.link == link }
            val answer = (step as? ScanStep.Answered)?.answer
            if (answer is ScanAnswer.Busy) {
                rest.value = restAfter(answer)
                asked.value = before?.settled()
                return
            }
            if (step.isAnAnswer()) usedUpAt = null
            val report =
                when (answer) {
                    is ScanAnswer.Report -> answer.report
                    ScanAnswer.NoReport -> null
                    else -> before?.report
                }
            asked.value = Asked(link, step, report, before = before?.settled()?.step)
        }

        /**
         * VirusTotal doesn't say whether the minute's or the day's questions are used up. A key that is refused again
         * has none left today: before a second question there was always a minute's rest. Whether that is still so
         * tomorrow, only tomorrow tells.
         */
        private fun restAfter(busy: ScanAnswer.Busy): ScanRest {
            val now = clock.instant()
            val today = now.dayStart()
            val again = busy.usedUp && usedUpAt?.let { it >= today } == true
            if (busy.usedUp) usedUpAt = now
            return if (again) {
                ScanRest(
                    today + Duration.ofDays(1),
                    today = true,
                )
            } else {
                ScanRest(now + MINUTE, today = false)
            }
        }

        private fun Instant.dayStart(): Instant = truncatedTo(ChronoUnit.DAYS)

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
 * @property before what stood there when the question was asked, or null when nothing did.
 */
data class Asked(
    val link: String,
    val step: ScanStep,
    val report: LinkReport?,
    val before: ScanStep? = null,
) {
    /** Without an open question: what stood there before it, or nothing. */
    fun settled(): Asked? =
        if (step == ScanStep.Asking || step == ScanStep.Scanning) {
            before?.let { copy(step = it, before = null) }
        } else {
            copy(before = null)
        }
}

/** @property today the questions of the whole day are used up, not only those of a minute. */
data class ScanRest(
    val until: Instant,
    val today: Boolean,
)

/**
 * @property hasKey null until the keys were read.
 * @property foundReport what flags the link as found, once a trace has led to another page and [asked] is about that.
 */
data class ScanUi(
    val hasKey: Boolean? = null,
    val asked: Asked? = null,
    val foundReport: LinkReport? = null,
    val rest: ScanRest? = null,
) {
    /** The same without what isn't about [link], so that a result never stands beside another link. */
    fun about(link: String?): ScanUi = if (asked?.link == link) this else copy(asked = null)
}

/**
 * The link VirusTotal is asked about, the one Open, Copy and Share act on, or null where there is no card: nothing
 * can be asked about a `mailto:`, and nobody should know about a page in the home network.
 */
internal fun LinkView.linkForScanners(trace: TraceAssessment?): String? {
    val leadsHome = trace?.result?.let { it.stop is TraceStop.PrivateAddress && it.hops.size == 1 } == true
    return actionLink.takeIf { traceHost != null && !leadsHome }
}

private fun LinkReport.asStep() = ScanStep.Answered(ScanAnswer.Report(this))

private fun ScanStep.isAboutKey() = this == ScanStep.KeyUnreadable || this == ScanStep.Answered(ScanAnswer.KeyRefused)

/** The question was taken, so the key still had one left. */
private fun ScanStep.isAnAnswer() =
    when (this) {
        ScanStep.Scanning, ScanStep.NotReady -> true
        is ScanStep.Answered ->
            answer is ScanAnswer.Report ||
                answer in setOf(ScanAnswer.NoReport, ScanAnswer.LinkRefused)
        ScanStep.Asking, ScanStep.KeyUnreadable -> false
    }
