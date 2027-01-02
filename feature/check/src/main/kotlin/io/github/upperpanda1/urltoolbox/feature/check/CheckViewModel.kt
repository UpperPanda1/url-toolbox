package io.github.upperpanda1.urltoolbox.feature.check

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceAssessment
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** How long typing must pause before the link is checked (ui-build-plan.md §4.3). */
internal const val DEBOUNCE_MS = 150L

/**
 * The Check screen's state (ui-build-plan.md §4.12). Checking runs offline as the text changes; tracing
 * contacts servers only after the reader taps Trace and, the first time, confirms the note (PR-2,
 * PR-3). The trace runs in [viewModelScope], so leaving the screen cancels it.
 * What VirusTotal knows is asked for only with its own key, in [LinkScan], and how old the site is in [LinkAge];
 * [KeepLink] saves the link when told to.
 */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList") // Hilt hands them over, and each is one thing the screen does.
@HiltViewModel
class CheckViewModel
    @Inject
    constructor(
        private val offline: OfflineCheck,
        private val tracer: TraceRunner,
        private val scan: LinkScan,
        private val age: LinkAge,
        private val library: KeepLink,
        private val settings: SettingsRepository,
        private val pendingInput: PendingCheckInput,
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
                    .mapLatest { Latest(it, offline.check(it)) }
                    .collect { latest.value = it }
            }
            viewModelScope.launch { scan.followKeys() }
            viewModelScope.launch {
                pendingInput.text.filterNotNull().collect { pending ->
                    if (!pendingInput.take(pending)) return@collect
                    // Also when it is the text already here: what was picked or put back here doesn't count.
                    start(pending.text, pending.oneLink, pending.putBack)
                    handOvers.update { it + 1 }
                    if (pending.trace) onEvent(CheckEvent.TraceRequested)
                }
            }
        }

        private val checked: Flow<CheckUiState> =
            combine(input, latest, trace, showNote, handOvers) { input, latest, trace, showNote, handOvers ->
                CheckUiState(
                    input.text,
                    if (input.text.isBlank()) CheckResult.Empty else latest.result,
                    trace,
                    showNote,
                    handOvers,
                )
            }.combine(scan.state) { state, scan -> state.copy(scan = scan) }

        val uiState: StateFlow<CheckUiState> =
            checked
                .combine(age.state(checked.map { it.site() })) { state, age -> state.copy(age = age) }
                .combine(library.state(checked.map { it.answer()?.toKeep })) { state, kept -> state.copy(kept = kept) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CheckUiState())

        fun onEvent(event: CheckEvent) {
            when (event) {
                is CheckEvent.InputChanged -> {
                    if (event.text == input.value.text) return
                    start(event.text, oneLink = false)
                }
                is CheckEvent.PutBack -> {
                    stopAsking()
                    keep.update { it + event.name }
                }
                is CheckEvent.LinkSelected -> {
                    if (event.index == selected.value) return
                    stopAsking()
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
                CheckEvent.LookUpRequested -> scan.ask(viewModelScope, scanNow = false, ::linkForScanners)
                CheckEvent.ScanRequested -> scan.ask(viewModelScope, scanNow = true, ::linkForScanners)
                CheckEvent.ScanCancelled -> scan.cancel()
                is CheckEvent.AgeRequested -> age.ask(viewModelScope, event.site)
                CheckEvent.AgeCancelled -> age.cancel()
                is CheckEvent.Keep -> library.keep(viewModelScope, event.link)
                CheckEvent.KeepFailureShown -> library.failureShown()
            }
        }

        /**
         * @param oneLink the text is one link, not a message that may hold several ([ToCheck.oneLink]).
         * @param putBack tracking parts to leave in ([ToCheck.putBack]).
         */
        private fun start(
            text: String,
            oneLink: Boolean,
            putBack: Set<String> = emptySet(),
        ) {
            stopAsking()
            keep.value = putBack
            selected.value = 0
            input.value = Input(text, oneLink)
            // Text past the engine's limit isn't checked, and saved state has little room.
            savedState[SAVED_INPUT] = text.take(MAX_INPUT_CHARS + 1)
            savedState[SAVED_ONE_LINK] = oneLink
        }

        /**
         * The link a trace would contact, from the check of the text as it is now: a tap during the
         * debounce waits for that check instead of tracing the link the card still shows.
         */
        private suspend fun currentTarget(): String? = freshCheck()?.cleanedUrl

        private suspend fun freshCheck(): UrlInspection? {
            val fresh = latest.first { it.request == Request(input.value, keep.value, selected.value) }
            return (fresh.result as? CheckResult.Checked)?.inspection
        }

        private suspend fun linkForScanners(): String? =
            freshCheck()?.linkForScanners(trace.value.assessment)?.takeIf(scan::mayAskAbout)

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
                                    hops += offline.onTheWay(event.hop)
                                    (trace.value as? TraceState.Running)?.copy(hops = hops.toList())
                                        ?: TraceState.Running(hops.toList(), "", viaProxy)
                                }
                                is TraceEvent.Finished -> {
                                    TraceState.Done(offline.assess(event.result), viaProxy)
                                }
                            }
                        // The way there is the link as found again, also when it was traced before.
                        freshCheck()?.let { scan.follow(linkForScanners(), found = it.linkForScanners(null)) }
                    }
                }
        }

        /** For another link, or the same one with other parts: nothing found before is about it. */
        private fun stopAsking() {
            stopTrace()
            scan.clear()
            age.cancel()
        }

        private fun stopTrace() {
            requestJob?.cancel()
            requestJob = null
            traceJob?.cancel()
            traceJob = null
            trace.value = TraceState.Idle
        }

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

private fun CheckUiState.site(): String? =
    (result as? CheckResult.Checked)?.inspection?.siteToAskAbout(trace.assessment)

private fun UrlInspection.linkForScanners(trace: TraceAssessment?) = present(this, trace).linkForScanners(trace)
