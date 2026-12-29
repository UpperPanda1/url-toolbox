package io.github.upperpanda1.urltoolbox.feature.scanner

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.barcode.DecodedBarcode
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.ProcessScannedCode
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.data.ScanOutcome
import io.github.upperpanda1.urltoolbox.core.data.ScannedCode
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The Scan screen's state. It never holds the camera: the screen shows the camera only while there is nothing else to
 * show, and hands every frame's result to [onFrame].
 */
@Suppress("LongParameterList") // Hilt hands them over, and each is one thing the screen does.
@HiltViewModel
class ScanViewModel
    @Inject
    constructor(
        private val process: ProcessScannedCode,
        private val read: ReadCode,
        private val library: LibraryRepository,
        private val pictures: PictureReader,
        private val shared: PendingPicture,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val state = MutableStateFlow(ScanUiState())
        val uiState: StateFlow<ScanUiState> = state.asStateFlow()

        private val rescan = RescanRule()
        private val snapped = MutableStateFlow(false)

        /** A result was closed, so the first thing the camera sees next may be the code just read. */
        private var justClosed = false

        /** Reading a code or a picture; while it runs, frames are ignored. */
        private var work: Job? = null

        /** What the codes of the current picture turned out to be, so looking twice isn't scanning twice. */
        private val opened = mutableMapOf<ScannedCode, ScanOutcome>()

        private var saving: Job? = null

        init {
            restore()
            viewModelScope.launch {
                shared.picture.filterNotNull().collect { picture ->
                    if (!shared.take(picture)) return@collect
                    // What the last code opened would lie over a message about this picture.
                    showSheet(null)
                    readPicture(picture)
                }
            }
        }

        /**
         * One camera frame was read. Called on the main thread.
         *
         * @param code what it held, or null.
         * @param now a clock that never goes back, in milliseconds.
         */
        fun onFrame(
            code: DecodedBarcode?,
            now: Long,
        ) {
            if (work?.isActive == true || state.value.sheet != null) return
            if (justClosed) {
                justClosed = false
                rescan.resume(now)
            }
            if (code == null) {
                state.update { it.copy(sameCodeInView = it.sameCodeInView && rescan.isWaiting(now)) }
            } else if (rescan.accept(code.text, now)) {
                snapped.value = false
                state.update { it.copy(found = true, sameCodeInView = false) }
                show(ScannedCode(code.text, code.format, ItemSource.CAMERA), others = null)
            } else {
                state.update { it.copy(sameCodeInView = true) }
            }
        }

        fun onEvent(event: ScanEvent) {
            when (event) {
                is ScanEvent.PicturePicked -> readPicture(event.picture)
                ScanEvent.NoPictureApp -> state.update { it.copy(message = ScanMessage.NoPictureApp) }
                is ScanEvent.CodePicked -> show(event.code.code, state.value.sheet as? ScanSheet.Choice)
                ScanEvent.SnapFinished -> snapped.value = true
                ScanEvent.Save -> save()
                ScanEvent.ShowOthers -> showSheet((state.value.sheet as? ScanSheet.Result)?.others)
                ScanEvent.SheetClosed -> {
                    work?.cancel()
                    justClosed = true
                    showSheet(null)
                }
                ScanEvent.MessageShown -> state.update { it.copy(message = null) }
            }
        }

        private fun show(
            code: ScannedCode,
            others: ScanSheet.Choice?,
        ) {
            if (work?.isActive == true) return
            work =
                viewModelScope.launch {
                    val outcome = opened[code] ?: process(code)
                    if (others != null) opened[code] = outcome
                    if (state.value.found) snapped.first { it }
                    showSheet(ScanSheet.Result(code, outcome, others))
                }
        }

        private fun readPicture(picture: Uri) {
            work?.cancel()
            opened.clear()
            state.update { it.copy(found = false) }
            work =
                viewModelScope.launch {
                    val patience =
                        launch {
                            delay(PATIENCE_MS)
                            state.update { it.copy(readingPicture = true) }
                        }
                    val codes = pictures.read(picture)?.map { ScannedCode(it.text, it.format, ItemSource.IMAGE) }
                    patience.cancel()
                    state.update { it.copy(readingPicture = false) }
                    when {
                        codes == null -> state.update { it.copy(message = ScanMessage.PictureUnreadable) }
                        codes.isEmpty() -> state.update { it.copy(message = ScanMessage.NoCodeInPicture) }
                        codes.size == 1 -> showSheet(ScanSheet.Result(codes.single(), process(codes.single())))
                        else -> showSheet(choice(codes))
                    }
                }
        }

        private suspend fun choice(codes: List<ScannedCode>): ScanSheet =
            withContext(dispatcher) {
                ScanSheet.Choice(codes.map { PictureCode(it, PayloadParser.parse(it.text, it.format)) })
            }

        private fun save() {
            val result = state.value.sheet as? ScanSheet.Result ?: return
            if (result.outcome.saved != null || saving?.isActive == true) return
            // Not `work`: closing the sheet right after the tap must not stop the saving.
            saving =
                viewModelScope.launch {
                    val outcome = result.outcome.copy(saved = process.save(result.code, result.outcome.reading))
                    if (result.others != null) opened[result.code] = outcome
                    if (state.value.sheet == result) showSheet(result.copy(outcome = outcome))
                }
        }

        private fun showSheet(sheet: ScanSheet?) {
            state.update { it.copy(sheet = sheet, found = false) }
            val code = (sheet as? ScanSheet.Result)?.code
            savedState[SAVED_CODE] = code?.let { arrayListOf(it.text, it.format.name, it.source.name) }
        }

        /** After Android stopped the app: the result that was open, read again but not counted as a new scan. */
        private fun restore() {
            val (text, format, source) = savedState.get<ArrayList<String>>(SAVED_CODE) ?: return
            val code = ScannedCode(text, BarcodeFormat.valueOf(format), ItemSource.valueOf(source))
            work =
                viewModelScope.launch {
                    val outcome = ScanOutcome(read.toShow(code.text, code.format), library.find(code.text))
                    showSheet(ScanSheet.Result(code, outcome))
                }
        }

        private companion object {
            const val SAVED_CODE = "code"

            /** A picture that is read sooner than this never shows a waiting message. */
            const val PATIENCE_MS = 300L
        }
    }
