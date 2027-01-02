package io.github.upperpanda1.urltoolbox.feature.check

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CheckViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val engine by lazy { UrlEngineFactory.create() }

    /** A trace script: each URL traced gets these events; [release] lets a paused script finish. */
    private class FakeTracer : TraceRunner {
        val traced = mutableListOf<String>()
        var cancelled = 0
        var proxy = false
        val release = CompletableDeferred<Unit>()
        var pauseAfterFirstHop = false

        override fun trace(url: String): Flow<TraceEvent> =
            flow {
                traced += url
                emit(TraceEvent.HopStarted(url, "bit.ly"))
                val first = Hop(url, 301, LeftBy.REDIRECT)
                emit(TraceEvent.HopDone(first))
                if (pauseAfterFirstHop) release.await()
                emit(TraceEvent.HopStarted("https://example.org/p", "example.org"))
                val last = Hop("https://example.org/p", 200)
                emit(TraceEvent.HopDone(last))
                emit(TraceEvent.Finished(TraceResult(listOf(first, last), TraceStop.Destination)))
            }.onCompletion { if (it != null) cancelled++ }

        override fun usesProxy(url: String) = proxy
    }

    private val tracer = FakeTracer()
    private val pending = PendingCheckInput()
    private val library = KeptInMemory()
    private val savedState = SavedStateHandle()
    private lateinit var settings: SettingsRepository
    private lateinit var scan: LinkScan

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        initOkHttpForTests()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): CheckViewModel {
        val store =
            PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = {
                folder.newFile("s.preferences_pb").also { it.delete() }
            })
        settings = SettingsRepository(store)
        scan = MadeUpScanners().scan(keysIn(folder.root, backgroundScope))
        return viewModelAgain()
    }

    /** Another one with the state Android kept, as after process death. */
    private fun viewModelAgain() =
        CheckViewModel(
            OfflineCheck({ engine }, dispatcher),
            tracer,
            scan,
            LinkAge(MadeUpRegister()),
            KeepLink(library),
            settings,
            pending,
            savedState,
        )

    private suspend fun ReceiveTurbine<CheckUiState>.awaitResult(test: (CheckUiState) -> Boolean): CheckUiState {
        while (true) {
            val state = awaitItem()
            if (test(state)) return state
        }
    }

    /** The check is there, and so is what the Library and the register's list say about the link. */
    private fun CheckUiState.isWhole() = result is CheckResult.Checked && kept.link != null && age.site != null

    private fun CheckUiState.checked() = (result as CheckResult.Checked).inspection

    @Test
    fun uiState_initially_isEmpty() =
        runTest(dispatcher) {
            viewModel().uiState.test { awaitItem() shouldBe CheckUiState() }
        }

    @Test
    fun inputChanged_link_isCheckedAfterTheDebounce() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                awaitItem()
                vm.onEvent(CheckEvent.InputChanged("http://example.com/"))
                awaitItem().apply {
                    input shouldBe "http://example.com/"
                    result shouldBe CheckResult.Empty
                }
                advanceTimeBy(DEBOUNCE_MS - 10)
                expectNoEvents()
                advanceTimeBy(20)
                awaitItem().checked().verdict shouldBe Verdict.CAUTION
                awaitItem().kept shouldBe KeptState("http://example.com/", itemId = null)
            }
        }

    @Test
    fun inputChanged_noLink_saysSo() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("just some words"))
                awaitResult { it.result != CheckResult.Empty }.result shouldBe CheckResult.NoLink
            }
        }

    @Test
    fun inputChanged_cleared_isEmptyAtOnce() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://example.com/"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.InputChanged(""))
                awaitResult { it.result == CheckResult.Empty }.input shouldBe ""
            }
        }

    @Test
    fun putBack_restoresThatPartOnly_andANewLinkForgetsIt() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://example.com/?utm_source=a&utm_medium=b"))
                awaitResult { it.result is CheckResult.Checked }.checked().removedParams.size shouldBe 2

                vm.onEvent(CheckEvent.PutBack("utm_source"))
                val put = awaitResult { it.result is CheckResult.Checked && it.checked().removedParams.size == 1 }
                put.checked().cleanedUrl shouldBe "https://example.com/?utm_source=a"

                vm.onEvent(CheckEvent.InputChanged("https://example.org/?utm_source=a"))
                awaitResult { it.result is CheckResult.Checked && it.checked().url!!.contains("example.org") }
                    .checked()
                    .removedParams
                    .size shouldBe 1
            }
        }

    @Test
    fun traceRequested_firstTime_showsTheNoteAndContactsNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.showTracerNote }
                vm.onEvent(CheckEvent.TracerNoteDismissed)
                awaitResult { !it.showTracerNote }.trace shouldBe TraceState.Idle
                advanceUntilIdle()
                tracer.traced.shouldBeEmpty()
                settings.tracerNoteSeen.first() shouldBe false
            }
        }

    @Test
    fun tracerNoteConfirmed_remembersAndTracesTheCleanedLink() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc?utm_source=x"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.showTracerNote }
                vm.onEvent(CheckEvent.TracerNoteConfirmed)
                val done = awaitResult { it.trace is TraceState.Done }
                done.showTracerNote shouldBe false
                (done.trace as TraceState.Done).assessment.destination shouldBe "https://example.org/p"
                tracer.traced shouldBe listOf("https://bit.ly/abc")
                settings.tracerNoteSeen.first() shouldBe true
            }
        }

    @Test
    fun traceRequested_afterTheNote_tracesWithoutAskingAgain() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                val done = awaitResult { it.trace is TraceState.Done }
                done.showTracerNote shouldBe false
            }
        }

    @Test
    fun trace_running_namesTheHostAndKeepsFinishedHops() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            tracer.pauseAfterFirstHop = true
            tracer.proxy = true
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                val running =
                    awaitResult {
                        (it.trace as? TraceState.Running)?.hops?.size == 1
                    }.trace as TraceState.Running
                running.contacting shouldBe "bit.ly"
                running.viaProxy shouldBe true
                running.hops.single().registrableDomain shouldBe "bit.ly"
                tracer.release.complete(Unit)
                awaitResult {
                    it.trace is TraceState.Done
                }.trace.shouldBeInstanceOf<TraceState.Done>().viaProxy shouldBe
                    true
            }
        }

    @Test
    fun traceCancelled_stopsTheTraceAndGoesBackToIdle() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            tracer.pauseAfterFirstHop = true
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { (it.trace as? TraceState.Running)?.hops?.size == 1 }
                vm.onEvent(CheckEvent.TraceCancelled)
                awaitResult { it.trace == TraceState.Idle }
                advanceUntilIdle()
                tracer.cancelled shouldBe 1
            }
        }

    @Test
    fun inputChanged_duringATrace_cancelsIt() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            tracer.pauseAfterFirstHop = true
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.trace is TraceState.Running }
                vm.onEvent(CheckEvent.InputChanged("https://example.com/"))
                awaitResult { it.trace == TraceState.Idle }
                advanceUntilIdle()
                tracer.cancelled shouldBe 1
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun traceRequested_withoutAWebLink_doesNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("mailto:a@example.com"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                advanceUntilIdle()
                tracer.traced.shouldBeEmpty()
                vm.uiState.value.showTracerNote shouldBe false
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun pendingInput_isTakenOnce() =
        runTest(dispatcher) {
            pending.offer(ToCheck("https://example.com/shared"))
            val vm = viewModel()
            vm.uiState.test {
                awaitResult { it.isWhole() }.input shouldBe "https://example.com/shared"
                pending.text.value shouldBe null
            }
        }

    /** Trace in a scan's result: the reader tapped it there, next to the server's name, so it isn't asked for twice. */
    @Test
    fun pendingInput_withATrace_startsItOnceTheLinkIsChecked() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            vm.uiState.test {
                pending.offer(ToCheck("https://bit.ly/abc", trace = true))
                awaitResult { it.trace is TraceState.Done }.checked().url shouldBe "https://bit.ly/abc"
            }
        }

    /** A code can hold a link with another one inside. The button named the first; nothing else may be contacted. */
    @Test
    fun pendingInput_oneLinkWithAnotherInside_isNeverSplit() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            val code = "https://good.example/a,http://other.example/"
            vm.uiState.test {
                pending.offer(ToCheck(code, trace = true, oneLink = true))
                val done = awaitResult { it.trace is TraceState.Done }
                (done.result as CheckResult.Checked).links.size shouldBe 1
                done.checked().registrableDomain shouldBe "good.example"
                tracer.traced.single().substringBefore(',') shouldBe "https://good.example/a"

                // Once the reader edits it, it is a text like any other.
                vm.onEvent(CheckEvent.InputChanged("$code "))
                (awaitResult { it.result is CheckResult.Checked && it.input.endsWith(" ") && it.linkCount == 2 })
                cancelAndIgnoreRemainingEvents()
            }
        }

    /** The same text again, after the reader had picked its second link: the hand-over starts from the first. */
    @Test
    fun pendingInput_theSameTextAgain_forgetsWhatWasPicked() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            val text = "http://first.example/ https://second.example/"
            vm.uiState.test {
                pending.offer(ToCheck(text))
                awaitResult { it.linkCount == 2 }
                vm.onEvent(CheckEvent.LinkSelected(1))
                awaitResult { (it.result as? CheckResult.Checked)?.selected == 1 }

                pending.offer(ToCheck(text, trace = true))
                awaitResult { it.trace is TraceState.Done }

                tracer.traced shouldBe listOf("http://first.example/")
                cancelAndIgnoreRemainingEvents()
            }
        }

    private val CheckUiState.linkCount get() = (result as? CheckResult.Checked)?.links?.size

    @Test
    fun pendingInput_withTheFirstTraceEver_stillShowsTheNote() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                pending.offer(ToCheck("https://bit.ly/abc", trace = true))
                awaitResult { it.showTracerNote }.trace shouldBe TraceState.Idle
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun traceRequested_afterAFinishedTrace_tracesAgain() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.trace is TraceState.Done }
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.trace is TraceState.Running }
                awaitResult { it.trace is TraceState.Done }
                tracer.traced shouldBe listOf("https://bit.ly/abc", "https://bit.ly/abc")
            }
        }

    @Test
    fun traceRequested_whileANewLinkWaitsToBeChecked_tracesTheNewLink() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/old"))
                awaitResult { it.result is CheckResult.Checked }
                // Typed, then tapped Trace before the debounce ran: the card still shows the old link.
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/new"))
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.trace is TraceState.Done }
                tracer.traced shouldBe listOf("https://bit.ly/new")
            }
        }

    @Test
    fun traceRequested_twiceQuickly_tracesOnce() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            tracer.pauseAfterFirstHop = true
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/abc"))
                awaitResult { it.result is CheckResult.Checked }
                vm.onEvent(CheckEvent.TraceRequested)
                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { (it.trace as? TraceState.Running)?.hops?.size == 1 }
                vm.onEvent(CheckEvent.TraceRequested)
                advanceUntilIdle()
                tracer.traced shouldBe listOf("https://bit.ly/abc")
                tracer.cancelled shouldBe 0
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun inputChanged_whileATraceRequestWaits_dropsTheRequest() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/one"))
                vm.onEvent(CheckEvent.TraceRequested)
                vm.onEvent(CheckEvent.InputChanged("https://bit.ly/two"))
                advanceUntilIdle()
                tracer.traced.shouldBeEmpty()
                vm.uiState.value.trace shouldBe TraceState.Idle
                cancelAndIgnoreRemainingEvents()
            }
        }

    /** From the Library: with the part taken out again it would be another link, and "Not saved". */
    @Test
    fun handedOver_withAPartPutBack_keepsItIn() =
        runTest(dispatcher) {
            val link = "https://example.com/a?utm_source=mine&fbclid=x"
            val vm = viewModel()
            vm.uiState.test {
                pending.offer(ToCheck(link, oneLink = true, putBack = setOf("utm_source")))
                awaitResult { it.result is CheckResult.Checked }.checked().cleanedUrl shouldBe
                    "https://example.com/a?utm_source=mine"
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun input_survivesTheAppBeingStopped() =
        runTest(dispatcher) {
            viewModel().onEvent(CheckEvent.InputChanged("https://example.com/kept"))

            viewModelAgain().uiState.test {
                val state = awaitResult { it.isWhole() }
                state.input shouldBe "https://example.com/kept"
            }
        }

    @Test
    fun severalLinks_theWorstShowsFirst_andAnotherCanBeChosen() =
        runTest(dispatcher) {
            val vm = viewModel()
            settings.markTracerNoteSeen()
            vm.uiState.test {
                vm.onEvent(
                    CheckEvent.InputChanged("https://example.com/?utm_source=a and https://paypa1.com/?utm_source=b"),
                )
                val first = awaitResult { it.result is CheckResult.Checked }.result as CheckResult.Checked
                first.links.size shouldBe 2
                first.inspection.url shouldBe "https://paypa1.com/?utm_source=b"

                vm.onEvent(CheckEvent.PutBack("utm_source"))
                vm.onEvent(CheckEvent.LinkSelected(1))
                val second = awaitResult { (it.result as? CheckResult.Checked)?.selected == 1 }
                // A part put back into one link isn't put back into the next.
                second.checked().cleanedUrl shouldBe "https://example.com/"

                vm.onEvent(CheckEvent.TraceRequested)
                awaitResult { it.trace is TraceState.Done }
                tracer.traced shouldBe listOf("https://example.com/")
                vm.onEvent(CheckEvent.LinkSelected(0))
                awaitResult { it.trace == TraceState.Idle && (it.result as CheckResult.Checked).selected == 0 }

                // A new text starts again at its own worst link.
                vm.onEvent(CheckEvent.LinkSelected(1))
                vm.onEvent(CheckEvent.InputChanged("https://example.net/"))
                awaitResult { (it.result as? CheckResult.Checked)?.inspection?.url == "https://example.net/" }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun inputChanged_textTooLongToReadWhole_isMarked() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.uiState.test {
                vm.onEvent(CheckEvent.InputChanged("https://example.com/ " + "x".repeat(9_000)))
                val result = awaitResult { it.isWhole() }.result as CheckResult.Checked
                result.partial shouldBe true
            }
        }
}
