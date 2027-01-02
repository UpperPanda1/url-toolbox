package io.github.upperpanda1.urltoolbox.feature.check

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.CardContext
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
    private val library = KeptInMemory()
    private lateinit var keys: ApiKeyStore
    private lateinit var scan: LinkScan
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
            var oneHop = false
            var hold: CompletableDeferred<Unit>? = null

            override fun trace(url: String): Flow<TraceEvent> =
                flow {
                    emit(TraceEvent.HopStarted(url, "bit.ly"))
                    hold?.await()
                    val hops = listOf(Hop(url, 301, LeftBy.REDIRECT), Hop("https://example.org/p?gclid=1", 200))
                    emit(TraceEvent.Finished(TraceResult(if (oneHop) hops.take(1) else hops, stop)))
                }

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
        scan = scanners.scan(keys, clock)
        vm =
            CheckViewModel(
                OfflineCheck({ engine }, dispatcher),
                tracer,
                scan,
                LinkAge(MadeUpRegister()),
                KeepLink(library),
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
            ui.scan.asked shouldBe Asked(LINK, ScanStep.Scanning, report(7).report, before = answered(report(7)))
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
            tap(CheckEvent.LookUpRequested)
            step shouldBe answered(ScanAnswer.NoReport)

            tap(CheckEvent.TraceRequested)
            ui.scan shouldBe ScanUi(hasKey = true)
            tap(CheckEvent.LookUpRequested)

            scanners.asked shouldContainExactly listOf("look up https://bit.ly/abc", "look up https://example.org/p")
        }

    @Test
    fun aTraceThatFoundNoOtherPage_keepsTheAnswer() =
        scanning("https://bit.ly/abc") {
            tracer.stop = TraceStop.Loop
            scanners.known = report(0)
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.TraceRequested)

            step shouldBe answered(report(0))
        }

    /** What scanners say about the short link counts on after a trace, and is the card's again on the next one. */
    @Test
    fun aFlaggedShortLink_isStillFlaggedAfterATrace() =
        scanning("https://bit.ly/abc") {
            scanners.known = report(7)
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.TraceRequested)
            ui.scan shouldBe ScanUi(hasKey = true, foundReport = report(7).report)

            scanners.known = report(1)
            tap(CheckEvent.LookUpRequested)
            step shouldBe answered(report(1))
            ui.scan.foundReport shouldBe report(7).report

            tracer.hold = CompletableDeferred()
            tap(CheckEvent.TraceRequested)
            ui.scan.foundReport.shouldBeNull()
            ui.scan.asked shouldBe Asked("https://bit.ly/abc", answered(report(7)), report(7).report)

            // The same page again: what was found about it before is still true.
            tracer.hold?.complete(Unit)
            runCurrent()
            step shouldBe answered(report(1))
            ui.scan.foundReport shouldBe report(7).report

            type("https://bit.ly/other")
            ui.scan shouldBe ScanUi(hasKey = true)
        }

    @Test
    fun aShortLinkNobodyFlags_leavesNothingBehindAfterATrace() =
        scanning("https://bit.ly/abc") {
            scanners.known = report(0)
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.TraceRequested)
            ui.scan shouldBe ScanUi(hasKey = true)
        }

    /** A page that answers 403 can be traced again. Meanwhile the card is about the link as found, and works. */
    @Test
    fun tracingAgainDuringAScan_stopsIt_andTheKeyStillWorks() =
        scanning("https://bit.ly/abc") {
            tracer.stop = TraceStop.ServerAnswered(403)
            tap(CheckEvent.TraceRequested)
            tap(CheckEvent.ScanRequested)
            ui.scan.asked?.link shouldBe "https://example.org/p"
            step shouldBe ScanStep.Scanning

            tracer.hold = CompletableDeferred()
            tap(CheckEvent.TraceRequested)
            tap(CheckEvent.TraceCancelled)
            ui.scan.asked.shouldBeNull()
            tap(CheckEvent.LookUpRequested)
            scanners.asked.last() shouldBe "look up https://bit.ly/abc"
            advanceTimeBy(200_000)
            scanners.asked.count { it.startsWith("progress") } shouldBe 0
        }

    /** Its name looks public, but the trace found the home network behind it. */
    @Test
    fun aLinkInTheHomeNetwork_isntAskedAboutOnceThatIsKnown() =
        scanning("https://nas.example.net/") {
            tracer.oneHop = true
            tracer.stop = TraceStop.PrivateAddress("nas.example.net")
            tap(CheckEvent.TraceRequested)
            tap(CheckEvent.LookUpRequested)
            ui.scan.home shouldBe "https://nas.example.net/"

            // Traced once more, and that stopped halfway: it is still the home network.
            tracer.hold = CompletableDeferred()
            tap(CheckEvent.TraceRequested)
            tap(CheckEvent.TraceCancelled)
            tap(CheckEvent.LookUpRequested)
            scanners.asked.shouldBeEmpty()

            type("https://example.org/")
            tap(CheckEvent.LookUpRequested)
            scanners.asked shouldContainExactly listOf("look up https://example.org/")
        }

    /** "Check your connection" is out of date once there was an answer, if only "too many". */
    @Test
    fun whatWentWrongBefore_doesntComeBack() =
        scanning {
            for (trouble in listOf(ScanAnswer.Unreachable(false), ScanAnswer.ServiceDown, ScanAnswer.KeyRefused)) {
                scanners.known = trouble
                tap(CheckEvent.LookUpRequested)
                step shouldBe answered(trouble)
                scanners.known = ScanAnswer.Busy(usedUp = false)
                tap(CheckEvent.LookUpRequested)
                withClue(trouble) { ui.scan.asked.shouldBeNull() }
                advanceTimeBy(61_000)
            }
        }

    /** What is known about the link isn't lost with a refused key. */
    @Test
    fun noReport_isThereAgainWithANewKey() =
        scanning {
            tap(CheckEvent.LookUpRequested)
            scanners.sentIn = ScanAnswer.KeyRefused
            tap(CheckEvent.ScanRequested)
            newKey("made-up-key-2")
            step shouldBe answered(ScanAnswer.NoReport)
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

            // A new day: refused once is only too fast again.
            tap(CheckEvent.LookUpRequested)
            ui.scan.rest?.today shouldBe false
            advanceTimeBy(61_000)
            tap(CheckEvent.LookUpRequested)
            ui.scan.rest shouldBe ScanRest(MIDNIGHT.plusSeconds(86_400), today = true)
        }

    @Test
    fun anAnswerInBetween_orOnlyTooFast_isNotTheDay() =
        scanning {
            for (between in listOf(report(0), ScanAnswer.NoReport, ScanAnswer.LinkRefused)) {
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

    /** The scan was accepted, so there were questions left; only its last look came too soon after others. */
    @Test
    fun aScanThatWasAccepted_isNotTheDayEither() =
        scanning {
            scanners.known = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.LookUpRequested)
            advanceTimeBy(61_000)
            scanners.result = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.ScanRequested)
            advanceTimeBy(121_000)

            ui.scan.asked.shouldBeNull()
            ui.scan.rest?.today shouldBe false
        }

    /** The way to a scan is there again after the rest, or a Cancel, without another look-up. */
    @Test
    fun noReport_staysAfterARest_andAfterCancel() =
        scanning {
            tap(CheckEvent.LookUpRequested)
            scanners.sentIn = ScanAnswer.Busy(usedUp = false)
            tap(CheckEvent.ScanRequested)
            step shouldBe answered(ScanAnswer.NoReport)
            ui.scan.rest?.today shouldBe false

            advanceTimeBy(61_000)
            scanners.sentIn = ScanAnswer.Scanning("scan-1")
            tap(CheckEvent.ScanRequested)
            step shouldBe ScanStep.Scanning
            tap(CheckEvent.ScanCancelled)
            step shouldBe answered(ScanAnswer.NoReport)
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
            scanners.sentIn = ScanAnswer.Busy(usedUp = true)
            tap(CheckEvent.ScanRequested)
            keys.save(KeyOwner.T_LY, ApiKey.of("made-up-key-5")!!)
            runCurrent()
            ui.scan.rest?.today shouldBe false

            keys.remove(KeyOwner.VIRUSTOTAL)
            runCurrent()
            ui.scan shouldBe ScanUi(hasKey = false)
        }

    /** The old key may be deleted by now, and its refusal would be blamed on the new one. */
    @Test
    fun aNewKeyDuringAScan_stopsIt() =
        scanning {
            tap(CheckEvent.LookUpRequested)
            tap(CheckEvent.ScanRequested)
            newKey("made-up-key-2")
            step shouldBe answered(ScanAnswer.NoReport)
            advanceTimeBy(200_000)
            scanners.asked.count { it.startsWith("progress") } shouldBe 0
        }

    /** Refused with a report from before: the report is there again with a new key. */
    @Test
    fun aRefusedKeyIsForgotten_theReportIsNot() =
        scanning {
            scanners.known = report(7)
            tap(CheckEvent.LookUpRequested)
            scanners.sentIn = ScanAnswer.KeyRefused
            tap(CheckEvent.ScanRequested)
            step shouldBe answered(ScanAnswer.KeyRefused)
            newKey("made-up-key-2")
            step shouldBe answered(report(7))
        }

    /** The screen looks again after some time elsewhere: the card must not go and come. */
    @Test
    fun lookingAgain_theKeyIsKnownAtOnce() = scanning { scan.state.first().hasKey shouldBe true }

    private fun TestScope.save() = tap(CheckEvent.Keep(ui.answer()!!.toKeep!!))

    /** A link that was checked may be private: what is in the Library is there because of a tap. */
    @Test
    fun nothingIsSaved_beforeATap() =
        scanning {
            scanners.known = report(5)
            tap(CheckEvent.LookUpRequested)

            ui.kept shouldBe KeptState(LINK, itemId = null)
            library.calls shouldBe 0
        }

    @Test
    fun save_keepsWhatTheCardShows_theCleanedLink_withVirusTotalsWord() =
        scanning("$LINK?utm_source=mail") {
            scanners.known = report(5)
            tap(CheckEvent.LookUpRequested)

            save()

            library.kept.value shouldBe mapOf(LINK to Verdict.DANGER)
            ui.kept shouldBe KeptState(LINK, itemId = 1, verdict = Verdict.DANGER)
        }

    /** Another link on the card is another question, and the page a trace led to is another link. */
    @Test
    fun saved_goesWithTheLinkOnTheCard() =
        scanning("https://bit.ly/3xYz") {
            save()
            ui.kept shouldBe KeptState("https://bit.ly/3xYz", itemId = 1, verdict = Verdict.UNKNOWN)

            tap(CheckEvent.TraceRequested)
            ui.kept shouldBe KeptState("https://example.org/p", itemId = null)
            save()
            library.kept.value.keys shouldContainExactly setOf("https://bit.ly/3xYz", "https://example.org/p")

            type("https://example.org/p?gclid=1")
            ui.kept shouldBe KeptState("https://example.org/p", itemId = 2, verdict = Verdict.SAFE)
            type("https://example.org/p?id=2")
            ui.kept shouldBe KeptState("https://example.org/p?id=2", itemId = null)
            type("no link")
            ui.kept shouldBe KeptState()
        }

    @Test
    fun putBack_theLinkWithThatPartIsWhatIsSaved() =
        scanning("$LINK?utm_source=mail") {
            tap(CheckEvent.PutBack("utm_source"))
            advanceTimeBy(DEBOUNCE_MS + 1)
            runCurrent()
            save()

            library.kept.value.keys shouldContainExactly setOf("$LINK?utm_source=mail")
        }

    /** Saved first, asked afterwards: the Library must not go on saying that it looks okay. */
    @Test
    fun aWarningAfterSaving_reachesTheLibrary_andNoneDoesForALinkThatIsNotThere() =
        scanning {
            scanners.known = report(5)
            tap(CheckEvent.LookUpRequested)
            library.kept.value.keys
                .shouldBeEmpty()

            type("https://example.org/b")
            save()
            library.kept.value shouldBe mapOf("https://example.org/b" to Verdict.LOOKS_OKAY)
            tap(CheckEvent.LookUpRequested)

            library.kept.value shouldBe mapOf("https://example.org/b" to Verdict.DANGER)
        }

    /** The kept link is the short one, and the trace moves the card to the page behind it. */
    @Test
    fun aWarningAboutThePageBehindIt_reachesTheLinkThatLedThere() =
        scanning("https://bit.ly/3xYz") {
            save()
            scanners.known = report(5)
            tap(CheckEvent.TraceRequested)
            library.kept.value shouldBe mapOf("https://bit.ly/3xYz" to Verdict.UNKNOWN)

            tap(CheckEvent.LookUpRequested)

            library.kept.value shouldBe mapOf("https://bit.ly/3xYz" to Verdict.DANGER)
        }

    /** Offline there is nothing against it, but there was. Only a new answer about this link says otherwise. */
    @Test
    fun aSavedWarning_isOnTheCard_untilVirusTotalIsAskedAgain() =
        scanning {
            library.kept.value = mapOf(LINK to Verdict.DANGER, "https://example.org/b" to Verdict.LOOKS_OKAY)
            runCurrent()
            ui.answer()!!.view.let { it.verdict to it.context } shouldBe (Verdict.DANGER to CardContext.Remembered)

            type("https://example.org/b")
            ui.answer()!!.view.verdict shouldBe Verdict.LOOKS_OKAY
            type(LINK)
            ui.answer()!!.view.verdict shouldBe Verdict.DANGER

            scanners.known = report(0)
            tap(CheckEvent.LookUpRequested)
            ui.answer()!!.view.verdict shouldBe Verdict.LOOKS_OKAY
        }

    @Test
    fun save_twoTaps_saveOnce() =
        scanning {
            library.hold = CompletableDeferred()
            save()
            save()
            library.hold?.complete(Unit)
            runCurrent()

            library.calls shouldBe 1
        }

    @Test
    fun save_onAFullPhone_saysSo_andCanBeTriedAgain() =
        scanning {
            library.full = true
            save()
            ui.kept shouldBe KeptState(LINK, itemId = null, failed = true)
            tap(CheckEvent.KeepFailureShown)
            ui.kept.failed shouldBe false

            library.full = false
            save()
            ui.kept shouldBe KeptState(LINK, itemId = 1, verdict = Verdict.LOOKS_OKAY)
        }

    /** Deleted in the Library meanwhile. */
    @Test
    fun saved_followsTheLibrary() =
        scanning {
            save()
            library.kept.value = emptyMap()
            runCurrent()

            ui.kept shouldBe KeptState(LINK, itemId = null)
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
