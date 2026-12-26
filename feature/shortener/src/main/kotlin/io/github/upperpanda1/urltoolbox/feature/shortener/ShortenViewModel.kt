package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.data.ShortenLink
import io.github.upperpanda1.urltoolbox.core.data.ShortenRequest
import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
        private val readLink: ReadLink,
        private val shorten: ShortenLink,
        private val services: ServiceChoice,
        private val pendingInput: PendingShortenInput,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        /** Kept in saved state, so a link is still there after Android stopped the app. */
        private val input =
            MutableStateFlow(
                Input(
                    savedState[SAVED_INPUT] ?: "",
                    asShown = savedState[SAVED_AS_SHOWN] ?: false,
                    keep = savedState.get<ArrayList<String>>(SAVED_KEEP).orEmpty().toSet(),
                ),
            )
        private val ending = savedState.getStateFlow(SAVED_ENDING, "")
        private val step =
            MutableStateFlow(
                // Waiting for a short link from a website: the browser is on show then, and Android may end this app.
                savedState.get<String>(SAVED_RETURNED)?.let { ShortenStep.HandedOff(it) } ?: ShortenStep.Form(),
            )
        private val noteFor = MutableStateFlow<ShortenerId?>(null)

        private var job: Job? = null
        private var reading: Job? = null

        /** The latest check with the input it was for, so that a link checked earlier is never sent. */
        private val latest = MutableStateFlow(input.value.copy(text = "") to (LinkToShorten.Nothing as LinkToShorten))

        init {
            viewModelScope.launch {
                input
                    .debounce { if (it.text.isBlank()) 0 else DEBOUNCE_MS }
                    .mapLatest { it to readLink(it.text, it.asShown, it.keep) }
                    .collect { latest.value = it }
            }
            // Another key: what was said about the one before doesn't count any more.
            viewModelScope.launch {
                services.keyChanges.collect {
                    step.update { if ((it as? ShortenStep.Form)?.problem.isAboutKey()) ShortenStep.Form() else it }
                }
            }
            (step.value as? ShortenStep.HandedOff)?.let { readReturned(it.text) }
            viewModelScope.launch {
                pendingInput.link.filterNotNull().collect { link ->
                    if (!pendingInput.take(link)) return@collect
                    savedState[SAVED_ENDING] = ""
                    val count = input.value.handOvers + 1
                    start(Input(link, asShown = true, keep = emptySet(), handOvers = count))
                }
            }
        }

        private val choice = combine(services.chosen, ending, ::Pair)

        val uiState: StateFlow<ShortenUiState> =
            combine(input, latest, choice, step, noteFor) { input, latest, (chosen, ending), step, noteFor ->
                ShortenUiState(
                    input = input.text,
                    link = if (input.text.isBlank()) LinkToShorten.Nothing else latest.second,
                    service = chosen.service,
                    ending = ending,
                    step = step,
                    noteFor = noteFor,
                    restsUntil = chosen.restsUntil,
                    keys = chosen.keys,
                    handOvers = input.handOvers,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShortenUiState())

        fun onEvent(event: ShortenEvent) {
            when (event) {
                is ShortenEvent.InputChanged ->
                    if (event.text != input.value.text) start(typed(event.text))
                is ShortenEvent.PutBack -> start(input.value.copy(keep = input.value.keep + event.name))
                is ShortenEvent.ServiceChosen ->
                    // Choosing the chosen one again must not stop what is being sent.
                    if (event.service != uiState.value.service) {
                        toForm()
                        viewModelScope.launch { services.choose(event.service) }
                    }
                is ShortenEvent.EndingChanged -> {
                    toForm()
                    savedState[SAVED_ENDING] = event.text.take(MAX_ENDING_CHARS)
                }
                is ShortenEvent.Shorten -> {
                    val withKey = event.service.keyOwner in uiState.value.keys
                    unlessBusy {
                        if (services.isNoteSeen()) send(event.service, withKey) else noteFor.value = event.service
                    }
                }
                is ShortenEvent.NoteConfirmed -> {
                    noteFor.value = null
                    val withKey = event.service.keyOwner in uiState.value.keys
                    unlessBusy {
                        services.markNoteSeen()
                        send(event.service, withKey)
                    }
                }
                ShortenEvent.NoteDismissed -> noteFor.value = null
                ShortenEvent.Cancelled -> toForm()
                is ShortenEvent.HandedOff ->
                    // Right after typing, the link that was copied may be the one from before.
                    if (step.value !is ShortenStep.HandedOff && event.link == checkedLink?.link) {
                        toForm()
                        step.value = ShortenStep.HandedOff()
                        savedState[SAVED_RETURNED] = ""
                    }
                is ShortenEvent.ShortLinkChanged -> readReturned(event.text)
                ShortenEvent.KeepShortLink -> unlessBusy { keepReturned() }
                ShortenEvent.Save -> unlessBusy { saveAgain() }
                ShortenEvent.Another -> {
                    savedState[SAVED_ENDING] = ""
                    start(typed(""))
                }
            }
        }

        private fun typed(text: String) = input.value.copy(text = text, asShown = false, keep = emptySet())

        private fun start(new: Input) {
            toForm()
            input.value = new
            // Never a part of a text: half a link would lead somewhere else.
            savedState[SAVED_INPUT] = new.text.takeIf { it.length <= MAX_SAVED_CHARS }.orEmpty()
            savedState[SAVED_AS_SHOWN] = new.asShown
            savedState[SAVED_KEEP] = ArrayList(new.keep)
        }

        /** Whatever was being sent or shown was for something else. */
        private fun toForm() {
            job?.cancel()
            job = null
            reading?.cancel()
            savedState.remove<String>(SAVED_RETURNED)
            noteFor.value = null
            step.value = ShortenStep.Form()
        }

        /** Runs [block] unless a tap is already being dealt with, so a double tap sends once. */
        private fun unlessBusy(block: suspend () -> Unit) {
            if (job?.isActive == true) return
            job = viewModelScope.launch { block() }
        }

        /** @param withKey whether the button that was tapped stood under "with your key". */
        private suspend fun send(
            service: ShortenerId,
            withKey: Boolean,
        ) {
            // A tap in the pause after typing waits for the check of the text as it is now.
            val found = linkNow() ?: return
            val wanted = ending.value
            val until = services.restsUntil(service)
            if (found.block != null || holdOf(service, found.link, wanted, until, withKey) != null) return
            step.value = ShortenStep.Sending(service)
            val request =
                ShortenRequest(
                    service,
                    found.link,
                    wanted.takeIf { service.ending(withKey) != null && it.isNotEmpty() },
                    found.inspection.verdict,
                    withKey,
                )
            val result = shorten(request)
            // Keeping a link that was made can't be stopped, so the reader may have moved on to another one meanwhile.
            currentCoroutineContext().ensureActive()
            step.value =
                when (result) {
                    is ShortenResult.Made -> ShortenStep.Done(result)
                    is ShortenResult.Failed -> ShortenStep.Form(services.problemOf(service, result.outcome))
                    ShortenResult.KeyUnreadable -> ShortenStep.Form(Problem.KeyUnreadable)
                }
        }

        private fun readReturned(text: String) {
            if (step.value !is ShortenStep.HandedOff) return
            // Until it is read again, nothing can be kept: it would be the link from before the last letter.
            step.value = ShortenStep.HandedOff(text)
            savedState[SAVED_RETURNED] = text.takeIf { it.length <= MAX_SAVED_CHARS }.orEmpty()
            reading?.cancel()
            reading =
                viewModelScope.launch {
                    val longLink = linkNow()?.link ?: return@launch
                    val found = readLink(text, asShown = false, keep = emptySet())
                    step.update { (it as? ShortenStep.HandedOff)?.copy(returned = returned(found, longLink)) ?: it }
                }
        }

        private suspend fun keepReturned() {
            val short = (step.value as? ShortenStep.HandedOff)?.returned as? Returned.ShortLink ?: return
            val long = linkNow() ?: return
            val link = NewShortLink(uiState.value.service, short.url, long.link, ending = null, long.inspection.verdict)
            val done = ShortenStep.Done(ShortenResult.Made(link, shorten.save(link), before = false))
            savedState.remove<String>(SAVED_RETURNED)
            step.value = done
        }

        /** The link in the field, if it has been checked as it is now. */
        private val checkedLink
            get() = latest.value.takeIf { it.first == input.value }?.second as? LinkToShorten.Found

        /** The same, once it has been. */
        private suspend fun linkNow() = latest.first { it.first == input.value }.second as? LinkToShorten.Found

        private suspend fun saveAgain() {
            val done = step.value as? ShortenStep.Done ?: return
            val saved = shorten.save(done.made.link) ?: return
            step.value = ShortenStep.Done(done.made.copy(saved = saved))
        }

        /**
         * @property asShown the link comes from a result and is used exactly as shown there, not cleaned again.
         * @property keep the removed parts the reader put back.
         */
        private data class Input(
            val text: String,
            val asShown: Boolean,
            val keep: Set<String>,
            val handOvers: Int = 0,
        )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val MAX_ENDING_CHARS = 64

            /** Saved state has little room; longer texts aren't links a service takes. */
            const val MAX_SAVED_CHARS = 10_000
            const val SAVED_RETURNED = "returned"
            const val SAVED_INPUT = "input"
            const val SAVED_AS_SHOWN = "asShown"
            const val SAVED_KEEP = "keep"
            const val SAVED_ENDING = "ending"
        }
    }
