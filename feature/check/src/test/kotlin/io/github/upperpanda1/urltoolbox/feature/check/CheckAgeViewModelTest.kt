package io.github.upperpanda1.urltoolbox.feature.check

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.OpenAction
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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

/** The age of the site in the view model (ui-build-plan.md §16): about which site, when, and what it changes. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CheckAgeViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val engine by lazy { UrlEngineFactory.create() }
    private val register = MadeUpRegister()
    private val library = KeptInMemory()
    private lateinit var vm: CheckViewModel

    private val tracer =
        object : TraceRunner {
            var hops = listOf(Hop("https://bit.ly/3xYz", 301, LeftBy.REDIRECT), Hop("https://shop.example.org/p", 200))
            var stop: TraceStop = TraceStop.Destination

            override fun trace(url: String): Flow<TraceEvent> =
                flow { emit(TraceEvent.Finished(TraceResult(hops, stop))) }

            override fun usesProxy(url: String) = false
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        initOkHttpForTests()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val answer get() = checkNotNull(vm.uiState.value.answer())
    private val age get() = answer.age

    private fun checking(
        link: String = LINK,
        test: suspend TestScope.() -> Unit,
    ) = runTest(dispatcher) {
        val store =
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("s.preferences_pb") }
        val settings = SettingsRepository(store)
        settings.markTracerNoteSeen()
        vm =
            CheckViewModel(
                OfflineCheck({ engine }, dispatcher),
                tracer,
                MadeUpScanners().scan(keysIn(folder.root, backgroundScope)),
                LinkAge(register),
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

    private fun TestScope.ask() = tap(CheckEvent.AgeRequested(checkNotNull(age).site))

    @Test
    fun nothingIsAsked_beforeATap_andTheCardNamesWhomItWouldAsk() =
        checking {
            advanceTimeBy(600_000)
            age shouldBe SiteAge("example.net", "register.example")
            register.asked.shouldBeEmpty()
        }

    @Test
    fun aNewSite_isACaution_andSaysWhy() =
        checking {
            answer.view.verdict shouldBe Verdict.LOOKS_OKAY
            register.known["example.net"] = registered(6)
            ask()

            age?.answer shouldBe registered(6)
            answer.view.verdict shouldBe Verdict.CAUTION
            answer.view.open shouldBe OpenAction.OpenAnyway
            answer.view.reasons.map { it.finding.kind to it.finding.evidence } shouldContainExactly
                listOf(FindingKind.NEW_SITE to "example.net")
            register.asked shouldContainExactly listOf("example.net")
        }

    @Test
    fun aNewSiteWithSomebodyElsesName_isADanger() =
        checking("https://paypal-login.example.net/") {
            // Already a caution because of the name.
            answer.view.verdict shouldBe Verdict.CAUTION
            register.known["example.net"] = registered(6)
            ask()
            answer.view.verdict shouldBe Verdict.DANGER
        }

    @Test
    fun anOldSite_orNoAnswer_changesNothing() =
        checking("http://www.example.net/") {
            val before = answer.view
            val answers =
                listOf(registered(30), registered(9_999), AgeAnswer.NoDate, AgeAnswer.NotFound, AgeAnswer.Refused)
            for (said in answers) {
                register.known["example.net"] = said
                ask()
                withClue("$said") {
                    age?.answer shouldBe said
                    answer.view shouldBe before
                }
            }
        }

    @Test
    fun twoTaps_askOnce() =
        checking {
            register.hold = CompletableDeferred()
            ask()
            age?.asking shouldBe true
            ask()
            register.asked shouldContainExactly listOf("example.net")
            register.hold?.complete(Unit)
            runCurrent()
            age shouldBe SiteAge("example.net", "register.example", answer = AgeAnswer.NotFound)
            register.asked shouldContainExactly listOf("example.net")
        }

    @Test
    fun cancel_bringsBackWhatWasThere_andAsksNoMore() =
        checking {
            register.known["example.net"] = AgeAnswer.Refused
            ask()
            register.hold = CompletableDeferred()
            ask()
            age?.asking shouldBe true

            tap(CheckEvent.AgeCancelled)
            age shouldBe SiteAge("example.net", "register.example", answer = AgeAnswer.Refused)
            register.known["example.net"] = registered(1)
            register.hold?.complete(Unit)
            runCurrent()
            age?.answer shouldBe AgeAnswer.Refused
        }

    /** Review focus 1: what was asked about one site never stands beside another. */
    @Test
    fun anotherLink_stopsTheQuestion_andHasItsOwnCard() =
        checking {
            register.known["example.net"] = registered(6)
            register.hold = CompletableDeferred()
            ask()
            type("https://www.example.com/")
            age shouldBe SiteAge("example.com", "register.example")
            register.hold?.complete(Unit)
            runCurrent()
            answer.view.verdict shouldBe Verdict.LOOKS_OKAY

            type(LINK)
            age?.answer.shouldBeNull()
        }

    @Test
    fun anotherPageOfTheSameSite_keepsTheAnswer() =
        checking {
            register.known["example.net"] = registered(6)
            ask()
            type("https://help.example.net/other")
            answer.view.verdict shouldBe Verdict.CAUTION
            type("https://www.example.com/")
            answer.view.verdict shouldBe Verdict.LOOKS_OKAY
            register.asked shouldContainExactly listOf("example.net")
        }

    /** Review focus 2. */
    @Test
    fun aShortLink_hasNoCard_untilTheTraceReachedAPage_andThenItIsAboutThatPage() =
        checking("https://bit.ly/3xYz") {
            age.shouldBeNull()
            tap(CheckEvent.TraceRequested)
            age shouldBe SiteAge("example.org", "register.example")

            register.known["example.org"] = registered(3)
            ask()
            answer.view.verdict shouldBe Verdict.CAUTION
            register.asked shouldContainExactly listOf("example.org")
        }

    @Test
    fun aTraceThatEndsOnTheShortenersOwnPage_hasNoCard() {
        tracer.hops = listOf(Hop("https://bit.ly/3xYz", 200))
        checking("https://bit.ly/3xYz") {
            tap(CheckEvent.TraceRequested)
            age.shouldBeNull()
        }
    }

    /** The card goes on about the link as found, and so does this. */
    @Test
    fun aTraceThatStoppedOnTheWay_isAboutTheLinkAsFound() {
        tracer.hops = listOf(Hop(LINK, 301, LeftBy.REDIRECT), Hop("https://www.example.com/", null))
        tracer.stop = TraceStop.Failed(FailReason.TIMEOUT)
        checking {
            tap(CheckEvent.TraceRequested)
            age?.site shouldBe "example.net"
        }
    }

    /** For a moment the state can hold the new link and whom to ask about the old one. */
    @Test
    fun whomToAsk_isNeverSaidAboutAnotherSite() {
        AgeUi("example.net", "register.example").about("example.com").shouldBeNull()
        AgeUi("example.net", "register.example").about(null).shouldBeNull()
    }

    /** A new site that sends the browser on to a well-known one is still a new site on the way. */
    @Test
    fun aTraceThatLeadsElsewhere_doesntForgetTheSiteAsFound() {
        tracer.hops = listOf(Hop(LINK, 301, LeftBy.REDIRECT), Hop("https://www.example.com/", 200))
        checking {
            register.known["example.net"] = registered(6)
            ask()
            tap(CheckEvent.TraceRequested)
            age shouldBe SiteAge("example.com", "register.example")
            answer.view.verdict shouldBe Verdict.CAUTION
            answer.view.reasons
                .single { it.finding.kind == FindingKind.NEW_SITE }
                .finding.evidence shouldBe "example.net"
        }
    }

    @Test
    fun whereThereIsNobodyToAsk_thereIsNoCard() =
        checking {
            for (link in listOf(
                "https://www.example.de/",
                "http://192.168.1.1/",
                "https://8.8.8.8/",
                "https://intranet/",
                "https://nas.home.arpa/",
                "mailto:ada@example.com",
            )) {
                type(link)
                withClue(link) { age.shouldBeNull() }
            }
        }

    /** A trace to an address made of numbers: not the site the link was on. */
    @Test
    fun aTraceToAnAddressOfNumbers_hasNoCard() {
        tracer.hops = listOf(Hop(LINK, 301, LeftBy.REDIRECT), Hop("https://8.8.8.8/", 200))
        checking {
            tap(CheckEvent.TraceRequested)
            age.shouldBeNull()
        }
    }

    /** D5: a site doesn't stay new, so a saved link doesn't keep this warning. Others stay as they were. */
    @Test
    fun aKeptLink_isntRememberedAsNew() =
        checking {
            register.known["example.net"] = registered(6)
            ask()
            answer.toKeep.shouldNotBeNull().verdict shouldBe Verdict.LOOKS_OKAY
            tap(CheckEvent.Keep(answer.toKeep!!))
            answer.view.verdict shouldBe Verdict.CAUTION
            library.kept.value shouldBe mapOf(LINK to Verdict.LOOKS_OKAY)
        }

    private companion object {
        const val LINK = "https://shop.example.net/pay?id=1"
    }
}
