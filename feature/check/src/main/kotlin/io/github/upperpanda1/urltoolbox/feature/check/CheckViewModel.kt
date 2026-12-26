package io.github.upperpanda1.urltoolbox.feature.check

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** How long typing must pause before the link is checked (ui-build-plan.md §4.3). */
internal const val DEBOUNCE_MS = 150L

/**
 * The Check screen's state (ui-build-plan.md §4.12). Checking runs offline as the text changes; tracing
 * contacts servers only after the reader taps Trace and, the first time, confirms the note (PR-2,
 * PR-3). The trace runs in [viewModelScope], so leaving the screen cancels it.
 *
 * The engine is a [Lazy] first touched on [defaultDispatcher]: building it loads the bundled rules,
 * which shouldn't happen on the main thread when the screen opens.
 */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class CheckViewModel
    @Inject
    constructor(
        private val inspector: Lazy<UrlInspector>,
        private val tracer: TraceRunner,
        private val settings: SettingsRepository,
        private val pendingInput: PendingCheckInput,
        @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        /** Kept in saved state, so a link typed before Android stopped the app is still there afterwards. */
        private val input =
            MutableStateFlow(Input(savedState[SAVED_INPUT] ?: "", savedState[SAVED_ONE_LINK] ?: false))
        private val keep = MutableStateFlow(emptySet<String>())
        private val selected = MutableStateFlow(0)
        private val trace = MutableStateFlow<TraceState>(TraceState.Idle)
        private val showNote = MutableStateFlow(false)
        private val handOvers = MutableStateFlow(0)
        private var traceJob: Job? = null

        /** A tap on Trace waiting for the check of the current text, or for the note setting. */
        private var requestJob: Job? = null

        /** The latest check and the text it was for, so a trace never uses a check of older text. */
        private val latest = MutableStateFlow(Latest(Request(Input("", false), emptySet(), 0), CheckResult.Empty))

        init {
            viewModelScope.launch {
                combine(input.debounce { if (it.text.isBlank()) 0 else DEBOUNCE_MS }, keep, selected, ::Request)
                    .mapLatest { Latest(it, check(it)) }
                    .collect { latest.value = it }
            }
            viewModelScope.launch {
                pendingInput.text.filterNotNull().collect { pending ->
                    if (!pendingInput.take(pending)) return@collect
                    // Also when it is the text already here: what was picked or put back before doesn't count.
                    start(pending.text, pending.oneLink)
                    handOvers.update { it + 1 }
                    if (pending.trace) onEvent(CheckEvent.TraceRequested)
                }
            }
        }

        val uiState: StateFlow<CheckUiState> =
            combine(input, latest, trace, showNote, handOvers) { input, latest, trace, showNote, handOvers ->
                CheckUiState(
                    input.text,
                    if (input.text.isBlank()) CheckResult.Empty else latest.result,
                    trace,
                    showNote,
                    handOvers,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CheckUiState())

        fun onEvent(event: CheckEvent) {
            when (event) {
                is CheckEvent.InputChanged -> {
                    if (event.text == input.value.text) return
                    start(event.text, oneLink = false)
                }
                is CheckEvent.PutBack -> {
                    stopTrace()
                    keep.update { it + event.name }
                }
                is CheckEvent.LinkSelected -> {
                    if (event.index == selected.value) return
                    stopTrace()
                    keep.value = emptySet()
                    selected.value = event.index
                }
                CheckEvent.TraceRequested -> requestTrace()
                CheckEvent.TracerNoteConfirmed -> {
                    showNote.value = false
                    whenNotBusy {
                        settings.markTracerNoteSeen()
                        currentTarget()?.let(::startTrace)
                    }
                }
                CheckEvent.TracerNoteDismissed -> showNote.value = false
                CheckEvent.TraceCancelled -> stopTrace()
            }
        }

        /** @param oneLink the text is one link, not a message that may hold several ([ToCheck.oneLink]). */
        private fun start(
            text: String,
            oneLink: Boolean,
        ) {
            stopTrace()
            keep.value = emptySet()
            selected.value = 0
            input.value = Input(text, oneLink)
            // Text past the engine's limit isn't checked, and saved state has little room.
            savedState[SAVED_INPUT] = text.take(MAX_INPUT_CHARS + 1)
            savedState[SAVED_ONE_LINK] = oneLink
        }

        private suspend fun check(request: Request): CheckResult =
            if (request.input.text.isBlank()) {
                CheckResult.Empty
            } else {
                withContext(defaultDispatcher) {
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

        /**
         * The link a trace would contact, from the check of the text as it is now: a tap during the
         * debounce waits for that check instead of tracing the link the card still shows.
         */
        private suspend fun currentTarget(): String? {
            val fresh = latest.first { it.request == Request(input.value, keep.value, selected.value) }
            return (fresh.result as? CheckResult.Checked)?.inspection?.cleanedUrl
        }

        private fun requestTrace() =
            whenNotBusy {
                val url = currentTarget() ?: return@whenNotBusy
                if (settings.tracerNoteSeen.first()) startTrace(url) else showNote.value = true
            }

        /** Runs [block] unless a trace or an earlier tap is still in progress, so a double tap traces once. */
        private fun whenNotBusy(block: suspend () -> Unit) {
            if (requestJob?.isActive == true || traceJob?.isActive == true) return
            requestJob = viewModelScope.launch { block() }
        }

        private fun startTrace(url: String) {
            traceJob =
                viewModelScope.launch {
                    val viaProxy = tracer.usesProxy(url)
                    val hops = mutableListOf<HopOnTheWay>()
                    tracer.trace(url).collect { event ->
                        trace.value =
                            when (event) {
                                is TraceEvent.HopStarted -> TraceState.Running(hops.toList(), event.host, viaProxy)
                                is TraceEvent.HopDone -> {
                                    hops += onTheWay(event.hop)
                                    (trace.value as? TraceState.Running)?.copy(hops = hops.toList())
                                        ?: TraceState.Running(hops.toList(), "", viaProxy)
                                }
                                is TraceEvent.Finished -> {
                                    val assessment =
                                        withContext(defaultDispatcher) { event.result.assess(inspector.get()) }
                                    TraceState.Done(assessment, viaProxy)
                                }
                            }
                    }
                }
        }

        private suspend fun onTheWay(hop: Hop): HopOnTheWay =
            withContext(defaultDispatcher) { HopOnTheWay(hop, inspector.get().inspectUrl(hop.url).registrableDomain) }

        private fun stopTrace() {
            requestJob?.cancel()
            requestJob = null
            traceJob?.cancel()
            traceJob = null
            trace.value = TraceState.Idle
        }

        private data class Input(
            val text: String,
            val oneLink: Boolean,
        )

        /** Everything a check depends on. */
        private data class Request(
            val input: Input,
            val keep: Set<String>,
            val selected: Int,
        )

        private data class Latest(
            val request: Request,
            val result: CheckResult,
        )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val SAVED_INPUT = "input"
            const val SAVED_ONE_LINK = "oneLink"
        }
    }
