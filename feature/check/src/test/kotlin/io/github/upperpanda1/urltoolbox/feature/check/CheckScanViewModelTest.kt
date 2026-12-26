package io.github.upperpanda1.urltoolbox.feature.check

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** The card VirusTotal in the view model (ui-build-plan.md §11): what is asked, about which link, and when it stops. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CheckScanViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val engine by lazy { UrlEngineFactory.create() }
    private val scanners = MadeUpScanners()
    private lateinit var keys: ApiKeyStore
    private lateinit var vm: CheckViewModel

    /** Goes with the test's time, from [START] on. */
    private val clock =
        object : Clock() {
            override fun instant(): Instant = START.plusMillis(dispatcher.scheduler.currentTime)

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }

    private val tracer =
        object : TraceRunner {
            var stop: TraceStop = TraceStop.Destination

            override fun trace(url: String): Flow<TraceEvent> =
                flowOf(
                    TraceEvent.Finished(
                        TraceResult(
                            listOf(Hop(url, 301, LeftBy.REDIRECT), Hop("https://example.org/p?gclid=1", 200)),
                            stop,
                        ),
                    ),
                )

            override fun usesProxy(url: String) = false
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        initOkHttpForTests()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val ui get() = vm.uiState.value
    private val step get() = ui.scan.asked?.step

    /** With a key saved, [link] checked, and somebody looking at the screen. */
    private fun scanning(
        link: String = LINK,
        key: String? = "made-up-key",
        test: suspend TestScope.() -> Unit,
    ) = runTest(dispatcher) {
        keys = keysIn(folder.root, backgroundScope)
        key?.let { keys.save(KeyOwner.VIRUSTOTAL, ApiKey.of(it)!!) shouldBe true }
        val store =
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("s.preferences_pb") }
        val settings = SettingsRepository(store)
        settings.markTracerNoteSeen()
        vm =
            CheckViewModel(
                OfflineCheck({ engine }, dispatcher),
                tracer,
                scanners.scan(keys, clock),
                settings,
                PendingCheckInput(),
                SavedStateHandle(),
            )
        backgroundScope.launch { vm.uiState.collect {} }
        type(link)
        test()
    }

    private fun TestScope.type(text: String) {
        vm.onEvent(CheckEvent.InputChanged(text))
        advanceTimeBy(DEBOUNCE_MS + 1)
        runCurrent()
    }

    private fun TestScope.tap(event: CheckEvent) {
        vm.onEvent(event)
        runCurrent()
    }

    private fun answered(answer: ScanAnswer) = ScanStep.Answered(answer)

    @Test
    fun nothingIsAsked_beforeATap() =
        scanning {
            advanceTimeBy(600_000)

            ui.scan shouldBe ScanUi(hasKey = true)
            scanners.asked.shouldBeEmpty()
        }

    @Test
    fun withoutAKey_itSaysSo() = scanning(key = null) { ui.scan shouldBe ScanUi(hasKey = false) }

    @Test
    fun lookUp_asksAboutTheCleanedLink_andOnceForTwoTaps() =
        scanning("$LINK?utm_source=mail") {
            scanners.known = report(5)
            scanners.hold = CompletableDeferred()

            vm.onEvent(CheckEvent.LookUpRequested)
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.ScanRequested)
            step shouldBe ScanStep.Asking
            scanners.hold?.complete(Unit)
            runCurrent()

            step shouldBe answered(report(5))
            ui.scan.asked?.link shouldBe LINK
            ui.scan.asked?.report shouldBe report(5).report
            scanners.asked shouldContainExactly listOf("look up $LINK")
        }

    /** The card still shows the link of before; the question is about the one that was typed. */
    @Test
    fun lookUp_whileTyping_waitsForTheCheck() =
        scanning {
            vm.onEvent(CheckEvent.InputChanged("https://example.net/new"))
            tap(CheckEvent.LookUpRequested)
            scanners.asked.shouldBeEmpty()

            advanceTimeBy(DEBOUNCE_MS + 1)
            runCurrent()
            scanners.asked shouldContainExactly listOf("look up https://example.net/new")
        }

    @Test
    fun aLinkWithoutACard_isNeverAskedAbout() =
        scanning {
            for (link in listOf("http://192.168.1.1/", "mailto:ada@example.com", "just words", "")) {
                type(link)
                tap(CheckEvent.LookUpRequested)
                withClue(link) { step.shouldBeNull() }
            }
            scanners.asked.shouldBeEmpty()
        }

    @Test
    fun haveScanned_waitsAndShowsTheResult() =
        scanning {
            tap(CheckEvent.LookUpRequested)
            step shouldBe answered(ScanAnswer.NoReport)
            tap(CheckEvent.ScanRequested)
            step shouldBe ScanStep.Scanning

            scanners.result = report(0)
            advanceTimeBy(20_001)
            step shouldBe answered(report(0))
        }

    /** Whatever changes the link stops the question and empties the card. */
    @Test
    fun anotherLink_stopsTheQuestion() =
        scanning("$LINK?utm_source=mail https://example.net/") {
            val changes =
                listOf(
                    CheckEvent.PutBack("utm_source"),
                    CheckEvent.LinkSelected(1),
                    CheckEvent.InputChanged("https://example.net/other"),
                )
            for (change in changes) {
                withClue(change) {
                    tap(CheckEvent.ScanRequested)
                    step shouldBe ScanStep.Scanning
                    val before = scanners.asked.size

                    tap(change)
                    ui.scan.asked.shouldBeNull()
                    advanceTimeBy(200_000)
                    scanners.asked.size shouldBe before
                }
            }
        }

    @Test
    fun cancel_stopsAsking_andShowsWhatWasKnown() =
        scanning {
            tap(CheckEvent.ScanRequested)
            tap(CheckEvent.ScanCancelled)
            ui.scan.asked.shouldBeNull()

            scanners.known = report(7)
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.ScanRequested)
            // Being scanned again takes nothing back from the verdict.
            ui.scan.asked shouldBe Asked(LINK, ScanStep.Scanning, report(7).report)
            tap(CheckEvent.ScanCancelled)
            step shouldBe answered(report(7))

            val before = scanners.asked.size
            advanceTimeBy(200_000)
            scanners.asked.size shouldBe before
        }

    @Test
    fun aFailedScan_keepsTheReportOfBefore_aNewAnswerReplacesIt() =
        scanning {
            scanners.known = report(7)
            tap(CheckEvent.LookUpRequested)
            scanners.sentIn = ScanAnswer.Unreachable(timedOut = false)
            tap(CheckEvent.ScanRequested)
            step shouldBe answered(ScanAnswer.Unreachable(timedOut = false))
            ui.scan.asked?.report shouldBe report(7).report

            scanners.known = ScanAnswer.NoReport
            tap(CheckEvent.LookUpRequested)
            ui.scan.asked
                ?.report
                .shouldBeNull()
        }

    @Test
    fun aTraceToAnotherPage_emptiesTheCard_andTheNextQuestionIsAboutThatPage() =
        scanning("https://bit.ly/abc") {
            scanners.known = report(1)
            tap(CheckEvent.LookUpRequested)
            step shouldBe answered(report(1))

            tap(CheckEvent.TraceRequested)
            ui.scan.asked.shouldBeNull()
            tap(CheckEvent.LookUpRequested)

            scanners.asked shouldContainExactly listOf("look up https://bit.ly/abc", "look up https://example.org/p")
        }

    @Test
    fun aTraceThatFoundNoOtherPage_keepsTheAnswer() =
        scanning("https://bit.ly/abc") {
            tracer.stop = TraceStop.Loop
            scanners.known = report(1)
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.TraceRequested)

            step shouldBe answered(report(1))
        }

    @Test
    fun aboutAnotherLink_nothingIsShown() {
        val scan = ScanUi(true, Asked(LINK, answered(report(7)), report(7).report))
        scan.about(LINK) shouldBe scan
        scan.about("https://example.net/") shouldBe ScanUi(true)
    }

    @Test
    fun tooManyQuestions_isAMinutesRest() =
        scanning {
            scanners.known = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.LookUpRequested)

            step.shouldBeNull()
            ui.scan.rest shouldBe ScanRest(clock.instant().plusSeconds(60), today = false)
            advanceTimeBy(59_000)
            ui.scan.rest?.today shouldBe false
            advanceTimeBy(2_000)
            ui.scan.rest.shouldBeNull()
        }

    @Test
    fun refusedAgainAfterTheRest_theDayIsUsedUp() =
        scanning {
            scanners.known = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.LookUpRequested)
            advanceTimeBy(61_000)
            tap(CheckEvent.LookUpRequested)

            ui.scan.rest shouldBe ScanRest(MIDNIGHT, today = true)
            advanceTimeBy(10 * HOUR_MS)
            ui.scan.rest?.today shouldBe true
            advanceTimeBy(4 * HOUR_MS)
            ui.scan.rest.shouldBeNull()
        }

    @Test
    fun anAnswerInBetween_orOnlyTooFast_isNotTheDay() =
        scanning {
            for (between in listOf(report(0), ScanAnswer.NoReport)) {
                scanners.known = ScanAnswer.Busy(usedUp = true)
                tap(CheckEvent.LookUpRequested)
                advanceTimeBy(61_000)
                scanners.known = between
                tap(CheckEvent.LookUpRequested)
                scanners.known = ScanAnswer.Busy(usedUp = true)
                tap(CheckEvent.LookUpRequested)
                withClue(between) { ui.scan.rest?.today shouldBe false }
                advanceTimeBy(61_000)
                scanners.known = between
                tap(CheckEvent.LookUpRequested)
            }

            scanners.known = ScanAnswer.Busy(usedUp = false)
            repeat(3) {
                tap(CheckEvent.LookUpRequested)
                ui.scan.rest?.today shouldBe false
                advanceTimeBy(61_000)
            }
        }

    @Test
    fun aRest_keepsTheReportOfBefore() =
        scanning {
            scanners.known = report(7)
            tap(CheckEvent.LookUpRequested)
            scanners.sentIn = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.ScanRequested)

            step shouldBe answered(report(7))
            ui.scan.rest?.today shouldBe false
        }

    @Test
    fun aNewKey_endsTheRest_andWhatWasWrongWithTheOldOne() =
        scanning {
            scanners.known = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.LookUpRequested)
            newKey("made-up-key-2")
            ui.scan shouldBe ScanUi(hasKey = true)

            scanners.known = ScanAnswer.KeyRefused
            tap(CheckEvent.LookUpRequested)
            step shouldBe answered(ScanAnswer.KeyRefused)
            newKey("made-up-key-3")
            ui.scan shouldBe ScanUi(hasKey = true)

            // The first refusal of a new key doesn't mean its day is over.
            scanners.known = ScanAnswer.Busy(usedUp = true)
            advanceTimeBy(100_000)
            tap(CheckEvent.LookUpRequested)
            ui.scan.rest?.today shouldBe false
        }

    @Test
    fun anotherServicesKey_leavesTheAnswer_removingThisOneClearsIt() =
        scanning {
            scanners.known = report(7)
            tap(CheckEvent.LookUpRequested)
            keys.save(KeyOwner.T_LY, ApiKey.of("made-up-key-4")!!)
            runCurrent()
            step shouldBe answered(report(7))

            keys.remove(KeyOwner.VIRUSTOTAL)
            runCurrent()
            ui.scan shouldBe ScanUi(hasKey = false)
        }

    private suspend fun TestScope.newKey(key: String) {
        keys.save(KeyOwner.VIRUSTOTAL, ApiKey.of(key)!!)
        runCurrent()
    }

    private companion object {
        const val LINK = "https://example.org/"
        const val HOUR_MS = 3_600_000L
        val START: Instant = Instant.parse("2026-12-26T10:00:00Z")
        val MIDNIGHT: Instant = Instant.parse("2026-12-27T00:00:00Z")
    }
}
