package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.ShortenLink
import io.github.upperpanda1.urltoolbox.core.data.ShortenRequest
import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** How long typing must pause before the link is checked, as on the Check screen. */
internal const val DEBOUNCE_MS = 150L

/**
 * The Make tab's short links (ui-build-plan.md §6). The link is checked offline as it changes; a service is asked only
 * after a tap on the button that names it, and the first time a note as well. One request at a time.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ShortenViewModel
    @Inject
    constructor(
        private val inspector: Lazy<UrlInspector>,
        private val shorten: ShortenLink,
        private val settings: SettingsRepository,
        private val pendingInput: PendingShortenInput,
        private val clock: Clock,
        @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        /** Kept in saved state, so a link is still there after Android stopped the app. */
        private val input =
            MutableStateFlow(
                Input(savedState[SAVED_INPUT] ?: "", asShown = savedState[SAVED_AS_SHOWN] ?: false, keep = emptySet()),
            )
        private val ending = savedState.getStateFlow(SAVED_ENDING, "")
        private val step = MutableStateFlow<ShortenStep>(ShortenStep.Form())
        private val noteFor = MutableStateFlow<ShortenerId?>(null)

        /** The services that said "too many requests", and until when each is left alone. */
        private val resting = MutableStateFlow(emptyMap<ShortenerId, Instant>())
        private var job: Job? = null

        /** The latest check with the input it was for, so that a link checked earlier is never sent. */
        private val latest = MutableStateFlow(input.value.copy(text = "") to (LinkToShorten.Nothing as LinkToShorten))

        init {
            viewModelScope.launch {
                input
                    .debounce { if (it.text.isBlank()) 0 else DEBOUNCE_MS }
                    .mapLatest { it to check(it) }
                    .collect { latest.value = it }
            }
            viewModelScope.launch {
                pendingInput.link.filterNotNull().collect { link ->
                    if (!pendingInput.take(link)) return@collect
                    savedState[SAVED_ENDING] = ""
                    start(Input(link, asShown = true, keep = emptySet()))
                }
            }
        }

        private val choice =
            combine(settings.shortener, ending, resting.flatMapLatest(::stillResting), ::Choice)

        val uiState: StateFlow<ShortenUiState> =
            combine(input, latest, choice, step, noteFor) { input, latest, choice, step, noteFor ->
                ShortenUiState(
                    input = input.text,
                    link = if (input.text.isBlank()) LinkToShorten.Nothing else latest.second,
                    service = choice.service,
                    ending = choice.ending,
                    step = step,
                    noteFor = noteFor,
                    restsUntil = choice.resting[choice.service],
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShortenUiState())

        fun onEvent(event: ShortenEvent) {
            when (event) {
                is ShortenEvent.InputChanged ->
                    if (event.text != input.value.text) start(Input(event.text, asShown = false, keep = emptySet()))
                is ShortenEvent.PutBack -> start(input.value.copy(keep = input.value.keep + event.name))
                is ShortenEvent.ServiceChosen -> {
                    toForm()
                    viewModelScope.launch { settings.setShortener(event.service) }
                }
                is ShortenEvent.EndingChanged -> {
                    toForm()
                    savedState[SAVED_ENDING] = event.text.take(MAX_ENDING_CHARS)
                }
                is ShortenEvent.Shorten ->
                    unlessBusy {
                        if (settings.shortenNoteSeen.first()) {
                            send(event.service)
                        } else {
                            noteFor.value =
                                event.service
                        }
                    }
                is ShortenEvent.NoteConfirmed -> {
                    noteFor.value = null
                    unlessBusy {
                        settings.markShortenNoteSeen()
                        send(event.service)
                    }
                }
                ShortenEvent.NoteDismissed -> noteFor.value = null
                ShortenEvent.Cancelled -> toForm()
                ShortenEvent.Save -> unlessBusy { saveAgain() }
                ShortenEvent.Another -> {
                    savedState[SAVED_ENDING] = ""
                    start(Input("", asShown = false, keep = emptySet()))
                }
            }
        }

        private fun start(new: Input) {
            toForm()
            input.value = new
            savedState[SAVED_INPUT] = new.text.take(MAX_SAVED_CHARS)
            savedState[SAVED_AS_SHOWN] = new.asShown
        }

        /** Whatever was being sent or shown was for something else. */
        private fun toForm() {
            job?.cancel()
            job = null
            noteFor.value = null
            step.value = ShortenStep.Form()
        }

        private suspend fun check(input: Input): LinkToShorten {
            if (input.text.isBlank()) return LinkToShorten.Nothing
            return withContext(defaultDispatcher) {
                val engine = inspector.get()
                if (input.asShown) {
                    val found = engine.inspectUrl(input.text)
                    val asItIs = engine.inspectUrl(input.text, keep = found.removedParams.map { it.name }.toSet())
                    if (asItIs.url == null) LinkToShorten.NoLink else LinkToShorten.Found(asItIs)
                } else {
                    firstLinkIn(input.text, engine.inspectAll(input.text, input.keep))
                }
            }
        }

        /** Runs [block] unless a tap is already being dealt with, so a double tap sends once. */
        private fun unlessBusy(block: suspend () -> Unit) {
            if (job?.isActive == true) return
            job = viewModelScope.launch { block() }
        }

        private suspend fun send(service: ShortenerId) {
            // A tap in the pause after typing waits for the check of the text as it is now.
            val found = latest.first { it.first == input.value }.second as? LinkToShorten.Found ?: return
            val wanted = ending.value
            val until = resting.value[service]?.takeIf { it > clock.instant() }
            if (found.block != null || holdOf(service, found.link, wanted, until) != null) return
            step.value = ShortenStep.Sending(service)
            val request =
                ShortenRequest(
                    service,
                    found.link,
                    wanted.takeIf { service.ending != null && it.isNotEmpty() },
                    found.inspection.verdict,
                )
            step.value =
                when (val result = shorten(request)) {
                    is ShortenResult.Made -> ShortenStep.Done(result)
                    is ShortenResult.Failed -> ShortenStep.Form(problemOf(service, result.outcome))
                }
        }

        /** "Too many requests" becomes a rest, which the screen shows instead of the button. */
        private fun problemOf(
            service: ShortenerId,
            outcome: ShortenOutcome,
        ): ShortenOutcome? {
            if (outcome !is ShortenOutcome.Busy) return outcome
            val until = clock.instant().plusSeconds(outcome.retryAfterSeconds ?: DEFAULT_REST_SECONDS)
            resting.update { it + (service to until) }
            return null
        }

        private suspend fun saveAgain() {
            val done = step.value as? ShortenStep.Done ?: return
            val saved = shorten.save(done.made.link) ?: return
            step.value = ShortenStep.Done(done.made.copy(saved = saved))
        }

        /**
         * The services in [all] whose time isn't up. Looks at the clock now and then instead of waiting once: a wait
         * stands still while the phone sleeps.
         */
        private fun stillResting(all: Map<ShortenerId, Instant>): Flow<Map<ShortenerId, Instant>> =
            flow {
                var left = all
                while (true) {
                    val now = clock.instant()
                    left = left.filterValues { it > now }
                    emit(left)
                    val next = left.values.minOrNull() ?: break
                    delay(Duration.between(now, next).toMillis().coerceAtMost(CLOCK_CHECK_MS))
                }
            }

        /**
         * @property asShown the link comes from a result and is used exactly as shown there, not cleaned again.
         * @property keep the removed parts the reader put back.
         */
        private data class Input(
            val text: String,
            val asShown: Boolean,
            val keep: Set<String>,
        )

        private class Choice(
            val service: ShortenerId,
            val ending: String,
            val resting: Map<ShortenerId, Instant>,
        )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val DEFAULT_REST_SECONDS = 60L
            const val CLOCK_CHECK_MS = 15_000L
            const val MAX_ENDING_CHARS = 64

            /** Saved state has little room; longer texts aren't links a service takes. */
            const val MAX_SAVED_CHARS = 10_000
            const val SAVED_INPUT = "input"
            const val SAVED_AS_SHOWN = "asShown"
            const val SAVED_ENDING = "ending"
        }
    }
