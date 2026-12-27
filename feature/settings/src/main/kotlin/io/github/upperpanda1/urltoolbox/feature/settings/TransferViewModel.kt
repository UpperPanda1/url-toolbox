package io.github.upperpanda1.urltoolbox.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.data.transfer.Export
import io.github.upperpanda1.urltoolbox.core.data.transfer.FileReading
import io.github.upperpanda1.urltoolbox.core.data.transfer.ImportSummary
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryContents
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryTransfer
import io.github.upperpanda1.urltoolbox.core.data.transfer.MAX_FILE_BYTES
import io.github.upperpanda1.urltoolbox.core.ui.file.ChosenPlace
import io.github.upperpanda1.urltoolbox.core.ui.file.PlaceReading
import io.github.upperpanda1.urltoolbox.core.ui.file.Written
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The card Library (ui-build-plan.md §12.4).
 *
 * @property items how many the library has.
 * @property doing what is going on; it can be cancelled.
 * @property problem why the last try came to nothing.
 */
data class TransferUiState(
    val items: Int = 0,
    val doing: Doing? = null,
    val question: Question? = null,
    val problem: Problem? = null,
    val message: TransferMessage? = null,
)

enum class Doing { EXPORTING, READING, IMPORTING }

sealed interface Question {
    data class Export(
        val contents: LibraryContents,
    ) : Question

    data class Import(
        val about: ImportSummary,
    ) : Question
}

sealed interface Problem {
    /** The library can't be read, or is more than a file may hold. */
    data object NotExported : Problem

    data object NotWritten : Problem

    /** Written, but the place didn't give it back. */
    data object NotChecked : Problem

    data object NotOpened : Problem

    data object NotOurs : Problem

    data object Damaged : Problem

    data object Newer : Problem

    data object TooBig : Problem

    data object NotSaved : Problem

    /** Without it, nobody can say what is new in the file. */
    data object LibraryUnreadable : Problem

    /** Nothing in the file can come in, for the reasons that [about] counts. */
    data class NothingToImport(
        val about: ImportSummary,
    ) : Problem
}

/** @property number tells one message from the next, which may say the same. */
data class TransferMessage(
    val what: TransferDone,
    val number: Int,
)

sealed interface TransferDone {
    data class Exported(
        val items: Int,
    ) : TransferDone

    data class Imported(
        val items: Int,
    ) : TransferDone

    /** Every item was here; only folders and tags came in. */
    data class NamesImported(
        val names: Int,
    ) : TransferDone

    data object AllHere : TransferDone

    /** The phone has no app that shows files. */
    data object NoApp : TransferDone
}

sealed interface TransferEvent {
    data object ExportTapped : TransferEvent

    /** Android's window is about to open: what the last try came to is no longer of interest. */
    data object ImportTapped : TransferEvent

    /** Where the new file goes. Can arrive in a new app, when Android ended the old one meanwhile. */
    data class PlaceChosen(
        val place: Uri,
    ) : TransferEvent

    data class FileChosen(
        val place: Uri,
    ) : TransferEvent

    data object ImportConfirmed : TransferEvent

    data object QuestionGone : TransferEvent

    data object Cancelled : TransferEvent

    data object NoApp : TransferEvent

    data object MessageGone : TransferEvent
}

/** Ends with the screen, and with it whatever is going on. An import that isn't finished then never happened. */
@HiltViewModel
class TransferViewModel
    @Inject
    constructor(
        private val transfer: LibraryTransfer,
        private val places: ChosenPlace,
    ) : ViewModel() {
        /** All but the number of items. */
        private val card = MutableStateFlow(TransferUiState())
        private var job: Job? = null
        private var messages = 0

        /** What the question before an import is about. */
        private var file: FileReading.Ready? = null

        /** Null until the library is counted. */
        val uiState: StateFlow<TransferUiState?> =
            combine(transfer.size, card) { size, card -> card.copy(items = size) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        fun onEvent(event: TransferEvent) {
            when (event) {
                TransferEvent.ExportTapped ->
                    // Asking takes no time, unless a cancelled one is still at work.
                    work(if (job?.isCompleted == false) Doing.EXPORTING else null) {
                        transfer.contents()?.let { TransferUiState(question = Question.Export(it)) }
                            ?: TransferUiState(problem = Problem.NotExported)
                    }
                TransferEvent.ImportTapped -> card.update { it.copy(problem = null) }
                is TransferEvent.PlaceChosen -> work(Doing.EXPORTING) { export(event.place) }
                is TransferEvent.FileChosen -> work(Doing.READING) { look(event.place) }
                TransferEvent.ImportConfirmed -> file?.let { work(Doing.IMPORTING) { import(it) } }
                TransferEvent.QuestionGone -> {
                    file = null
                    card.update { it.copy(question = null) }
                }
                TransferEvent.Cancelled -> {
                    job?.cancel()
                    card.value = TransferUiState()
                }
                TransferEvent.NoApp -> card.value = done(TransferDone.NoApp)
                TransferEvent.MessageGone -> card.update { it.copy(message = null) }
            }
        }

        /** One thing at a time: a second tap while the first is at work does nothing. */
        private fun work(
            doing: Doing?,
            block: suspend () -> TransferUiState,
        ) {
            if (job?.isActive == true) return
            card.value = TransferUiState(doing = doing)
            val before = job
            job =
                viewModelScope.launch {
                    // One that was cancelled may still wait for a slow place, and then tidy up there.
                    // This one waits for it even when it is cancelled itself, so that the next one waits for both.
                    withContext(NonCancellable) { before?.join() }
                    card.value = block()
                }
        }

        private suspend fun export(place: Uri): TransferUiState {
            var file: Export? = null
            val written = places.writeChecked(place) { transfer.export().also { file = it }?.bytes }
            val items = file?.items ?: return TransferUiState(problem = Problem.NotExported)
            return when (written) {
                Written.CHECKED -> done(TransferDone.Exported(items))
                Written.UNSURE -> TransferUiState(problem = Problem.NotChecked)
                Written.FAILED -> TransferUiState(problem = Problem.NotWritten)
            }
        }

        private suspend fun look(place: Uri): TransferUiState =
            when (val file = places.read(place, MAX_FILE_BYTES)) {
                is PlaceReading.Bytes -> look(transfer.read(file.bytes))
                PlaceReading.TooMuch -> TransferUiState(problem = Problem.TooBig)
                PlaceReading.Failed -> TransferUiState(problem = Problem.NotOpened)
            }

        private fun look(file: FileReading): TransferUiState =
            when (file) {
                is FileReading.Ready -> {
                    val about = file.about
                    when {
                        about.added + about.completed + about.names > 0 -> {
                            this.file = file
                            TransferUiState(question = Question.Import(about))
                        }
                        about.expired + about.unreadable > 0 ->
                            TransferUiState(problem = Problem.NothingToImport(about))
                        else -> done(TransferDone.AllHere)
                    }
                }
                FileReading.NotOurs -> TransferUiState(problem = Problem.NotOurs)
                FileReading.Damaged -> TransferUiState(problem = Problem.Damaged)
                FileReading.Newer -> TransferUiState(problem = Problem.Newer)
                FileReading.TooBig -> TransferUiState(problem = Problem.TooBig)
                FileReading.LibraryUnreadable -> TransferUiState(problem = Problem.LibraryUnreadable)
            }

        private suspend fun import(file: FileReading.Ready): TransferUiState {
            this.file = null
            val imported = file.import() ?: return TransferUiState(problem = Problem.NotSaved)
            return done(
                when {
                    imported.items > 0 -> TransferDone.Imported(imported.items)
                    file.about.names > 0 -> TransferDone.NamesImported(file.about.names)
                    else -> TransferDone.AllHere
                },
            )
        }

        private fun done(what: TransferDone) = TransferUiState(message = TransferMessage(what, ++messages))

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
