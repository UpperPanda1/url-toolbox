package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.MadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.NewMadeCode
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The Make tab's QR codes (ui-build-plan.md §7). The code follows the typing, offline; nothing is kept until the
 * reader asks for it. While the next code is worked out the last one stays on show, and Save means the one on show.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MakeCodeViewModel
    @Inject
    constructor(
        private val readText: ReadCodeText,
        private val codes: MadeCodeRepository,
        private val settings: SettingsRepository,
        private val pendingInput: PendingCodeInput,
        private val savedState: SavedStateHandle,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        /** Kept in saved state, so a text is still there after Android stopped the app. */
        private val input =
            MutableStateFlow(
                Input(
                    savedState[SAVED_INPUT] ?: "",
                    asGiven = savedState[SAVED_AS_GIVEN] ?: false,
                    keep = savedState.get<ArrayList<String>>(SAVED_KEEP).orEmpty().toSet(),
                ),
            )

        /** The look in which this input is in the Library, by name, or null. */
        private val savedLook = savedState.getStateFlow<String?>(SAVED_LOOK, null)
        private val saveFailed = MutableStateFlow(false)
        private var saving: Job? = null
        private var choosing: Job? = null

        /** The latest code with the input it was made from. */
        private val latest = MutableStateFlow(Input("") to (CodeOnShow.None as CodeOnShow))

        init {
            viewModelScope.launch { input.mapLatest { it to codeOf(it) }.collect { latest.value = it } }
            viewModelScope.launch {
                pendingInput.text.filterNotNull().collect {
                    val count = input.value.handOvers + 1
                    if (pendingInput.take(it)) start(Input(it, asGiven = true, handOvers = count))
                }
            }
        }

        val uiState: StateFlow<MakeCodeUiState> =
            combine(input, latest, settings.look, savedLook, saveFailed) { input, latest, look, savedLook, saveFailed ->
                val waiting = input.asGiven && latest.first != input
                MakeCodeUiState(
                    input = if (waiting) "" else input.text,
                    handOvers = input.handOvers,
                    code = if (waiting || input.text.isBlank()) CodeOnShow.None else latest.second,
                    look = look,
                    saved = savedLook == look.name,
                    saveFailed = saveFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MakeCodeUiState())

        fun onEvent(event: MakeCodeEvent) {
            when (event) {
                is MakeCodeEvent.InputChanged -> if (event.text != input.value.text) start(typed(event.text))
                is MakeCodeEvent.PutBack -> start(input.value.copy(keep = input.value.keep + event.name))
                is MakeCodeEvent.LookChosen ->
                    choosing = viewModelScope.launch { settings.setLook(event.look) }
                MakeCodeEvent.Save ->
                    // A double tap saves once.
                    if (saving?.isActive != true) saving = viewModelScope.launch { save() }
                MakeCodeEvent.SaveFailureShown -> saveFailed.value = false
                MakeCodeEvent.Another -> start(typed(""))
            }
        }

        private fun typed(text: String) = Input(text, handOvers = input.value.handOvers)

        private fun start(new: Input) {
            input.value = new
            saveFailed.value = false
            savedState[SAVED_LOOK] = null
            // Never a part of a text: half of it would make a code that says something else.
            savedState[SAVED_INPUT] = new.text.takeIf { it.length <= MAX_SAVED_CHARS }.orEmpty()
            savedState[SAVED_AS_GIVEN] = new.asGiven
            savedState[SAVED_KEEP] = ArrayList(new.keep)
        }

        private suspend fun codeOf(input: Input): CodeOnShow {
            val text =
                readText(input.text, input.asGiven, input.keep) as? CodeText.Ready ?: return CodeOnShow.None
            val made = withContext(dispatcher) { MadeCode.of(text.text, text.payload, text.inspection) }
            return if (made == null) CodeOnShow.TooLong else CodeOnShow.Ready(made, text.inspection)
        }

        private suspend fun save() {
            val (madeFrom, code) = latest.value
            if (code !is CodeOnShow.Ready) return
            // A look tapped just before may still be on its way to the settings file.
            choosing?.join()
            val look = settings.look.first()
            val new = NewMadeCode(code.made.text, code.made.payload.type, code.inspection?.verdict, look)
            val item = codes.save(new)
            // The reader may have typed on meanwhile; what is there now isn't what was saved.
            if (input.value != madeFrom) return
            if (item == null) saveFailed.value = true else savedState[SAVED_LOOK] = look.name
        }

        /**
         * @property asGiven the text comes from a result and is used to the last character.
         * @property keep the removed parts of a link that the reader put back.
         */
        private data class Input(
            val text: String,
            val asGiven: Boolean = false,
            val keep: Set<String> = emptySet(),
            val handOvers: Int = 0,
        )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L

            /** Saved state has little room. No code holds this much. */
            const val MAX_SAVED_CHARS = 10_000
            const val SAVED_INPUT = "input"
            const val SAVED_AS_GIVEN = "asGiven"
            const val SAVED_KEEP = "keep"
            const val SAVED_LOOK = "savedLook"
        }
    }
