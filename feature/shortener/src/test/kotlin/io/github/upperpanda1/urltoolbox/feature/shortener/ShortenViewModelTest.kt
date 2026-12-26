package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.data.ShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.ShortenLink
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.IS_GD
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.SPOO_ME
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.TINYURL
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.V_GD
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.ShortenBlock
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ShortenViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val engine by lazy { UrlEngineFactory.create() }
    private val pending = PendingShortenInput()
    private val savedState = SavedStateHandle()
    private lateinit var settings: SettingsRepository

    /** What each service was asked, and what it says; [gate] holds the answer back. */
    private val sent = mutableListOf<Triple<ShortenerId, String, String?>>()
    private var answer: ShortenOutcome = ShortenOutcome.Made("https://spoo.me/x7Kq2a")
    private var gate: CompletableDeferred<Unit>? = null
    private var storageFull = false

    /** Holds back the storing of a link that was made. */
    private var saving: CompletableDeferred<Unit>? = null
    private val stored = mutableListOf<NewShortLink>()

    private val links =
        object : ShortLinkRepository {
            override suspend fun save(link: NewShortLink): SavedItem {
                saving?.await()
                if (storageFull) throw android.database.sqlite.SQLiteFullException()
                stored += link
                return item(link)
            }

            override suspend fun find(
                service: ShortenerId,
                longUrl: String,
            ) = stored.lastOrNull { it.service == service && it.longUrl == longUrl && it.ending == null }?.let(::item)
        }

    private fun item(link: NewShortLink) =
        SavedItem(
            1,
            ItemKind.SHORT_LINK,
            link.shortUrl,
            ContentType.URL,
            null,
            link.verdict,
            null,
            ItemSource.SHORTENER,
            1,
            0,
            0,
            link.service,
            link.longUrl,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        initOkHttpForTests()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The phone's clock, in step with the test's. */
    private fun TestScope.clock() =
        object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant(): Instant = NOW.plusMillis(testScheduler.currentTime)
        }

    private suspend fun TestScope.viewModel(noteSeen: Boolean = true): ShortenViewModel {
        val file = folder.root.resolve("s.preferences_pb")
        settings =
            SettingsRepository(PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file }))
        if (noteSeen) settings.markShortenNoteSeen()
        val shortener =
            ShortenLink({ service, link, ending, _ ->
                sent += Triple(service, link, ending)
                gate?.await()
                answer
            }, links) { StoredKey.None }
        val vm = ShortenViewModel(ReadLink({ engine }, dispatcher), shortener, settings, pending, clock(), savedState)
        backgroundScope.launch { vm.uiState.collect { } }
        settle()
        return vm
    }

    /** Past the pause after typing, without running into what waits for a clock. */
    private fun TestScope.settle() {
        advanceTimeBy(DEBOUNCE_MS + 50)
        runCurrent()
    }

    private fun TestScope.type(
        vm: ShortenViewModel,
        text: String = LEMON,
    ) {
        vm.onEvent(ShortenEvent.InputChanged(text))
        settle()
    }

    private fun TestScope.tap(
        vm: ShortenViewModel,
        service: ShortenerId = vm.uiState.value.service,
    ) {
        vm.onEvent(ShortenEvent.Shorten(service))
        settle()
    }

    private val ShortenViewModel.state get() = uiState.value
    private val ShortenViewModel.problem get() = ((state.step as ShortenStep.Form).problem as Problem.Answer?)?.outcome
    private val ShortenViewModel.made get() = (state.step as ShortenStep.Done).made

    @Test
    fun atFirst_isEmptyWithSpooMe() = runTest(dispatcher) { viewModel().state shouldBe ShortenUiState() }

    @Test
    fun typing_checksTheLinkAndSendsNothing() =
        runTest(dispatcher) {
            val vm = viewModel()

            type(vm, "https://shop.example.com/sale?utm_source=mail")

            vm.state.link
                .shouldBeInstanceOf<LinkToShorten.Found>()
                .link shouldBe "https://shop.example.com/sale"
            sent.shouldBeEmpty()
        }

    @Test
    fun shorten_sendsTheCleanedLinkOnce_andShowsTheResult() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "https://shop.example.com/sale?utm_source=mail")

            tap(vm)

            sent shouldContainExactly listOf(Triple(SPOO_ME, "https://shop.example.com/sale", null))
            vm.made.link shouldBe
                NewShortLink(
                    SPOO_ME,
                    "https://spoo.me/x7Kq2a",
                    "https://shop.example.com/sale",
                    null,
                    Verdict.LOOKS_OKAY,
                )
            vm.made.saved.shouldNotBeNull()
            stored.size shouldBe 1
        }

    @Test
    fun putBack_isWhatGetsSent() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "https://shop.example.com/sale?utm_source=mail&fbclid=1")

            vm.onEvent(ShortenEvent.PutBack("utm_source"))
            settle()
            tap(vm)

            sent.single().second shouldBe "https://shop.example.com/sale?utm_source=mail"
        }

    /** Review focus 2. */
    @Test
    fun doubleTap_sendsOnce() =
        runTest(dispatcher) {
            gate = CompletableDeferred()
            val vm = viewModel()
            type(vm)

            vm.onEvent(ShortenEvent.Shorten(SPOO_ME))
            vm.onEvent(ShortenEvent.Shorten(SPOO_ME))
            settle()
            vm.onEvent(ShortenEvent.Shorten(SPOO_ME))
            settle()
            vm.state.step shouldBe ShortenStep.Sending(SPOO_ME)
            gate?.complete(Unit)
            settle()

            sent.size shouldBe 1
            vm.state.step.shouldBeInstanceOf<ShortenStep.Done>()
        }

    /** The button named is.gd when it was tapped; a choice made right after must not redirect the link. */
    @Test
    fun shorten_goesToTheServiceTheButtonNamed() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)

            vm.onEvent(ShortenEvent.Shorten(IS_GD))
            vm.onEvent(ShortenEvent.ServiceChosen(V_GD))
            settle()

            sent.map { it.first } shouldBe emptyList()
            tap(vm)
            sent.map { it.first } shouldContainExactly listOf(V_GD)
        }

    /** A tap in the pause after typing waits for the new text's check instead of sending the old link. */
    @Test
    fun shorten_rightAfterTyping_sendsTheNewLink() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "https://example.org/old")

            vm.onEvent(ShortenEvent.InputChanged("https://example.org/new"))
            vm.onEvent(ShortenEvent.Shorten(SPOO_ME))
            settle()

            sent.map { it.second } shouldContainExactly listOf("https://example.org/new")
        }

    @Test
    fun note_firstTime_sendsOnlyAfterItIsConfirmed_andNeverShowsAgain() =
        runTest(dispatcher) {
            val vm = viewModel(noteSeen = false)
            type(vm)

            tap(vm)
            vm.state.noteFor shouldBe SPOO_ME
            sent.shouldBeEmpty()

            vm.onEvent(ShortenEvent.NoteDismissed)
            settle()
            vm.state.noteFor.shouldBeNull()
            sent.shouldBeEmpty()

            tap(vm)
            vm.onEvent(ShortenEvent.NoteConfirmed(SPOO_ME))
            settle()
            sent.size shouldBe 1

            vm.onEvent(ShortenEvent.Another)
            type(vm, "https://example.net/")
            tap(vm)
            vm.state.noteFor.shouldBeNull()
            sent.size shouldBe 2
        }

    @Test
    fun cancel_whileSending_goesBackToTheForm() =
        runTest(dispatcher) {
            gate = CompletableDeferred()
            val vm = viewModel()
            type(vm)
            tap(vm)

            vm.onEvent(ShortenEvent.Cancelled)
            settle()

            vm.state.step shouldBe ShortenStep.Form()
            vm.state.input shouldBe LEMON
            stored.shouldBeEmpty()
        }

    @Test
    fun service_isRememberedForTheNextTime() =
        runTest(dispatcher) {
            val vm = viewModel()

            vm.onEvent(ShortenEvent.ServiceChosen(IS_GD))
            settle()

            vm.state.service shouldBe IS_GD
            settings.shortener.first() shouldBe IS_GD
        }

    @Test
    fun ending_isSentOnlyWhereItFits() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.EndingChanged("lemon-tart"))
            vm.onEvent(ShortenEvent.ServiceChosen(IS_GD))
            settle()

            tap(vm)
            sent.shouldBeEmpty()

            vm.onEvent(ShortenEvent.ServiceChosen(TINYURL))
            settle()
            tap(vm)
            sent shouldContainExactly listOf(Triple(TINYURL, LEMON, null))
            stored.single().ending.shouldBeNull()

            vm.onEvent(ShortenEvent.Another)
            type(vm)
            vm.onEvent(ShortenEvent.EndingChanged("lemon-tart"))
            vm.onEvent(ShortenEvent.ServiceChosen(SPOO_ME))
            settle()
            tap(vm)
            sent.last() shouldBe Triple(SPOO_ME, LEMON, "lemon-tart")
        }

    @Test
    fun blockedLinks_areNeverSent() =
        runTest(dispatcher) {
            val vm = viewModel()
            for (link in listOf("https://bit.ly/3xYz", "http://192.168.1.1/", "mailto:ada@example.com", "hello", "")) {
                type(vm, link)
                tap(vm)
            }
            sent.shouldBeEmpty()
        }

    @Test
    fun problem_showsAndGoesWhenAnythingChanges() =
        runTest(dispatcher) {
            answer = ShortenOutcome.EndingUnavailable
            val vm = viewModel()
            type(vm)
            val changes =
                listOf(
                    ShortenEvent.EndingChanged("lemon"),
                    ShortenEvent.ServiceChosen(IS_GD),
                    ShortenEvent.InputChanged("https://example.net/"),
                )
            for (change in changes) {
                tap(vm)
                vm.problem shouldBe ShortenOutcome.EndingUnavailable
                vm.onEvent(change)
                settle()
                vm.problem.shouldBeNull()
            }
        }

    @Test
    fun busyService_restsUntilTheTimeItNamed_othersWorkMeanwhile() =
        runTest(dispatcher) {
            answer = ShortenOutcome.Busy(120)
            val vm = viewModel()
            type(vm)
            val asked = NOW.plusMillis(testScheduler.currentTime)
            tap(vm)

            vm.problem.shouldBeNull()
            vm.state.restsUntil shouldBe asked.plusSeconds(120)
            tap(vm)
            sent.size shouldBe 1

            answer = ShortenOutcome.Unreachable(timedOut = false)
            vm.onEvent(ShortenEvent.ServiceChosen(IS_GD))
            settle()
            vm.state.restsUntil.shouldBeNull()
            tap(vm)
            sent.size shouldBe 2

            vm.onEvent(ShortenEvent.ServiceChosen(SPOO_ME))
            settle()
            vm.state.restsUntil.shouldNotBeNull()
            advanceTimeBy(121_000)
            runCurrent()
            vm.state.restsUntil.shouldBeNull()
            tap(vm)
            sent.size shouldBe 3
        }

    @Test
    fun busyWithoutATime_restsAMinute() =
        runTest(dispatcher) {
            answer = ShortenOutcome.Busy(null)
            val vm = viewModel()
            type(vm)
            tap(vm)

            advanceTimeBy(58_000)
            runCurrent()
            vm.state.restsUntil.shouldNotBeNull()
            advanceTimeBy(3_000)
            runCurrent()
            vm.state.restsUntil.shouldBeNull()
        }

    /** Review focus 5. */
    @Test
    fun phoneFull_showsTheLink_andSaveTriesAgain() =
        runTest(dispatcher) {
            storageFull = true
            val vm = viewModel()
            type(vm)
            tap(vm)
            vm.made.link.shortUrl shouldBe "https://spoo.me/x7Kq2a"
            vm.made.saved.shouldBeNull()

            storageFull = false
            vm.onEvent(ShortenEvent.Save)
            settle()

            vm.made.saved.shouldNotBeNull()
            sent.size shouldBe 1
        }

    @Test
    fun another_clearsTheLinkAndTheEnding_keepsTheService() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.EndingChanged("lemon"))
            vm.onEvent(ShortenEvent.ServiceChosen(V_GD))
            settle()
            tap(vm)

            vm.onEvent(ShortenEvent.Another)
            settle()

            vm.state shouldBe ShortenUiState(service = V_GD)
        }

    /** A part put back on the result stays, though cleaning would remove it here. */
    @Test
    fun handedOver_isSentExactlyAsShownThere() =
        runTest(dispatcher) {
            val vm = viewModel()
            pending.offer("https://shop.example.com/sale?utm_source=mail")
            settle()

            vm.state.input shouldBe "https://shop.example.com/sale?utm_source=mail"
            vm.state.link
                .shouldBeInstanceOf<LinkToShorten.Found>()
                .inspection.removedParams
                .shouldBeEmpty()
            sent.shouldBeEmpty()
            tap(vm)
            sent.single().second shouldBe "https://shop.example.com/sale?utm_source=mail"
            pending.link.value.shouldBeNull()
        }

    /** A second link handed over replaces the first one's result. */
    @Test
    fun handedOver_overAnOldResult_startsFresh() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.EndingChanged("lemon"))
            tap(vm)
            vm.state.step.shouldBeInstanceOf<ShortenStep.Done>()

            pending.offer("https://example.net/")
            settle()

            vm.state.step shouldBe ShortenStep.Form()
            vm.state.ending shouldBe ""
        }

    @Test
    fun afterProcessDeath_theInputIsStillThere() =
        runTest(dispatcher) {
            val vm = viewModel()
            pending.offer("https://shop.example.com/sale?utm_source=mail")
            settle()
            vm.onEvent(ShortenEvent.EndingChanged("lemon"))
            settle()

            val again = restarted()

            again.state.ending shouldBe "lemon"
            again.state.link.shouldBeInstanceOf<LinkToShorten.Found>().run {
                link shouldBe "https://shop.example.com/sale?utm_source=mail"
                block shouldBe null as ShortenBlock?
            }
        }

    /** The link would otherwise be cleaned again, and a campaign would lose its part without anyone noticing. */
    @Test
    fun afterProcessDeath_aPartThatWasPutBackIsStillThere() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "https://shop.example.com/sale?utm_source=mail&fbclid=1")
            vm.onEvent(ShortenEvent.PutBack("utm_source"))
            settle()

            restarted()
                .state.link
                .shouldBeInstanceOf<LinkToShorten.Found>()
                .link shouldBe
                "https://shop.example.com/sale?utm_source=mail"
        }

    /** Half a link would lead somewhere else; nothing is better. */
    @Test
    fun afterProcessDeath_aHugeTextIsGone_notCut() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "https://example.org/" + "a".repeat(20_000))

            restarted().state shouldBe ShortenUiState()
        }

    /** "Try again in 0 seconds" must not look as if the tap had done nothing. */
    @Test
    fun busyWithNoTimeToWait_restsAMinuteToo() =
        runTest(dispatcher) {
            answer = ShortenOutcome.Busy(0)
            val vm = viewModel()
            type(vm)
            tap(vm)

            vm.state.restsUntil.shouldNotBeNull()
        }

    /** The link may already be made, and would then be neither shown nor kept. */
    @Test
    fun choosingTheSameServiceWhileSending_changesNothing() =
        runTest(dispatcher) {
            gate = CompletableDeferred()
            val vm = viewModel()
            type(vm)
            tap(vm)

            vm.onEvent(ShortenEvent.ServiceChosen(SPOO_ME))
            settle()
            vm.state.step shouldBe ShortenStep.Sending(SPOO_ME)

            gate?.complete(Unit)
            settle()
            vm.state.step.shouldBeInstanceOf<ShortenStep.Done>()
        }

    /** The old link is kept, but it must not take the place of what the reader is typing now. */
    @Test
    fun editingWhileTheLinkIsBeingSaved_keepsTheEdit() =
        runTest(dispatcher) {
            saving = CompletableDeferred()
            val vm = viewModel()
            type(vm)
            tap(vm)
            vm.state.step shouldBe ShortenStep.Sending(SPOO_ME)

            type(vm, "https://example.net/")
            saving?.complete(Unit)
            settle()

            stored.size shouldBe 1
            vm.state.step shouldBe ShortenStep.Form()
            vm.state.input shouldBe "https://example.net/"
        }

    /** The app after Android stopped it: a new ViewModel with what was saved. */
    private fun TestScope.restarted(): ShortenViewModel {
        val again =
            ShortenViewModel(
                ReadLink({ engine }, dispatcher),
                ShortenLink({ _, _, _, _ -> answer }, links) { StoredKey.None },
                settings,
                PendingShortenInput(),
                clock(),
                savedState,
            )
        backgroundScope.launch { again.uiState.collect { } }
        settle()
        return again
    }

    private companion object {
        const val LEMON = "https://www.example.org/lemon"
        val NOW: Instant = Instant.parse("2026-12-23T14:00:00Z")
    }
}
