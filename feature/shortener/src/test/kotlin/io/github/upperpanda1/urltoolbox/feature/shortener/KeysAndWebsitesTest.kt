package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.IS_GD
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.SMARTLNKS
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.TINYURL
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.T_LY
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The services of M5b: with the person's own key, and by way of a website. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class KeysAndWebsitesTest : ShortenViewModelHarness() {
    private val key = ApiKey.of("made-up-key-1")!!

    @Test
    fun tlyWithoutAKey_isHeld_andSendsNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.ServiceChosen(T_LY))
            settle()

            vm.state.withKey shouldBe false
            holdOf(T_LY, LEMON, "", null, vm.state.withKey) shouldBe Hold.NeedsKey(T_LY)
            tap(vm)
            sent.shouldBeEmpty()

            // Added in Settings meanwhile.
            keys.save(KeyOwner.T_LY, key)
            settle()
            vm.state.withKey shouldBe true
            answer = ShortenOutcome.Made("https://t.ly/x7K")
            tap(vm)
            sentKeys shouldContainExactly listOf(key)
            vm.made.withKey shouldBe true
        }

    /** The rule for endings comes with the key; an ending typed before stays, and is only sent where it counts. */
    @Test
    fun tinyUrl_takesAnEndingOnlyWithAKey() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.EndingChanged("lemon"))
            vm.onEvent(ShortenEvent.ServiceChosen(TINYURL))
            settle()
            vm.state.endingRule.shouldBeNull()
            answer = ShortenOutcome.Made("https://tinyurl.com/x7K")
            tap(vm)

            keys.save(KeyOwner.TINYURL, key)
            settle()
            vm.onEvent(ShortenEvent.Another)
            type(vm)
            vm.onEvent(ShortenEvent.EndingChanged("lemon"))
            settle()
            vm.state.endingRule.shouldNotBeNull()
            tap(vm)

            sent.map { it.third } shouldContainExactly listOf(null, "lemon")
            sentKeys shouldContainExactly listOf(null, key)
        }

    /** M5b review focus 1. */
    @Test
    fun tinyUrlAfterAddingAKey_makesTheLinkAnew() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.ServiceChosen(TINYURL))
            settle()
            answer = ShortenOutcome.Made("https://tinyurl.com/countdown")
            tap(vm)
            keys.save(KeyOwner.TINYURL, key)
            answer = ShortenOutcome.Made("https://tinyurl.com/clean")
            vm.onEvent(ShortenEvent.Another)
            type(vm)

            tap(vm)

            vm.made.link.shortUrl shouldBe "https://tinyurl.com/clean"
        }

    /** M5b review focus 2: said, nothing sent, and gone as soon as there is another key. */
    @Test
    fun aKeyThatCanNotBeRead_isSaid_untilItIsReplaced() =
        runTest(dispatcher) {
            val vm = viewModel { keys.save(KeyOwner.TINYURL, key) }
            type(vm)
            vm.onEvent(ShortenEvent.ServiceChosen(TINYURL))
            settle()
            box.lost = true
            tap(vm)
            vm.state.step shouldBe ShortenStep.Form(Problem.KeyUnreadable)
            sent.shouldBeEmpty()

            box.lost = false
            keys.save(KeyOwner.TINYURL, key)
            settle()
            vm.state.step shouldBe ShortenStep.Form()
        }

    @Test
    fun aRefusedKey_isSaid_untilItIsReplaced_butOtherProblemsStay() =
        runTest(dispatcher) {
            val vm = viewModel { keys.save(KeyOwner.T_LY, key) }
            type(vm)
            vm.onEvent(ShortenEvent.ServiceChosen(T_LY))
            settle()
            answer = ShortenOutcome.KeyRefused
            tap(vm)
            vm.problem shouldBe ShortenOutcome.KeyRefused
            keys.save(KeyOwner.T_LY, key)
            settle()
            vm.problem.shouldBeNull()

            answer = ShortenOutcome.ServiceDown
            tap(vm)
            keys.save(KeyOwner.T_LY, key)
            settle()
            vm.problem shouldBe ShortenOutcome.ServiceDown
        }

    @Test
    fun removingTheKeyOfTheChosenService_holdsIt() =
        runTest(dispatcher) {
            val vm = viewModel { keys.save(KeyOwner.T_LY, key) }
            type(vm)
            vm.onEvent(ShortenEvent.ServiceChosen(T_LY))
            settle()
            keys.remove(KeyOwner.T_LY)
            settle()

            vm.state.withKey shouldBe false
            tap(vm)
            sent.shouldBeEmpty()
        }

    // SmartLnks

    private suspend fun TestScope.handedOff(): ShortenViewModel {
        val vm = viewModel(noteSeen = false)
        type(vm)
        vm.onEvent(ShortenEvent.ServiceChosen(SMARTLNKS))
        settle()
        vm.onEvent(ShortenEvent.HandedOff(LEMON))
        settle()
        return vm
    }

    private val ShortenViewModel.returned get() = (state.step as ShortenStep.HandedOff).returned

    @Test
    fun smartLnks_whatIsBroughtBackIsKept_andNobodyIsAsked() =
        runTest(dispatcher) {
            val vm = handedOff()
            vm.returned shouldBe Returned.Nothing
            vm.state.noteFor.shouldBeNull()

            vm.onEvent(ShortenEvent.ShortLinkChanged("Here: https://smartlnks.com/x7K"))
            settle()
            vm.returned shouldBe Returned.ShortLink("https://smartlnks.com/x7K")
            vm.onEvent(ShortenEvent.KeepShortLink)
            settle()

            stored.single() shouldBe
                NewShortLink(SMARTLNKS, "https://smartlnks.com/x7K", LEMON, null, Verdict.LOOKS_OKAY)
            vm.made.saved.shouldNotBeNull()
            sent.shouldBeEmpty()
        }

    @Test
    fun smartLnks_whatIsNoShortLink_canNotBeKept() =
        runTest(dispatcher) {
            val vm = handedOff()
            val wrong =
                mapOf(
                    "" to Returned.Nothing,
                    "hello" to Returned.NoLink,
                    LEMON to Returned.LongLink,
                    "http://192.168.1.1/x" to Returned.NoLink,
                    "mailto:a@example.org" to Returned.NoLink,
                )
            for ((text, expected) in wrong) {
                vm.onEvent(ShortenEvent.ShortLinkChanged(text))
                settle()
                vm.returned shouldBe expected
                vm.onEvent(ShortenEvent.KeepShortLink)
                settle()
            }
            stored.shouldBeEmpty()

            // The letter just typed counts at once, not the link from before it.
            vm.onEvent(ShortenEvent.ShortLinkChanged("https://go.example/a"))
            settle()
            vm.onEvent(ShortenEvent.ShortLinkChanged("https://go.example/ab"))
            vm.onEvent(ShortenEvent.KeepShortLink)
            settle()
            stored.map { it.shortUrl } shouldNotContain "https://go.example/a"
        }

    /** Tapped in the pause after typing: the link from before was copied, so nothing may be kept as the new one's. */
    @Test
    fun smartLnks_aLinkThatIsNoLongerInTheField_isNotHandedOff() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm)
            vm.onEvent(ShortenEvent.ServiceChosen(SMARTLNKS))
            settle()
            vm.onEvent(ShortenEvent.InputChanged("https://example.net/"))
            vm.onEvent(ShortenEvent.HandedOff(LEMON))
            vm.state.step shouldBe ShortenStep.Form()
            settle()
            vm.onEvent(ShortenEvent.HandedOff(LEMON))
            settle()
            vm.state.step shouldBe ShortenStep.Form()

            vm.onEvent(ShortenEvent.HandedOff("https://example.net/"))
            settle()
            vm.returned shouldBe Returned.Nothing
        }

    /** M5b review focus 4: the browser is on show meanwhile, and Android may end the app behind it. */
    @Test
    fun smartLnks_isStillWaitingAfterARestart() =
        runTest(dispatcher) {
            val vm = handedOff()
            vm.onEvent(ShortenEvent.ShortLinkChanged("https://smartlnks.com/x7K"))
            settle()

            val again = restarted()

            again.state.input shouldBe LEMON
            again.returned shouldBe Returned.ShortLink("https://smartlnks.com/x7K")
            again.onEvent(ShortenEvent.KeepShortLink)
            settle()
            stored.single().longUrl shouldBe LEMON
            // Done: nothing waits any more.
            restarted().state.step shouldBe ShortenStep.Form()
        }

    @Test
    fun smartLnks_anotherLinkOrService_endsTheWaiting() =
        runTest(dispatcher) {
            val vm = handedOff()
            vm.onEvent(ShortenEvent.ServiceChosen(IS_GD))
            settle()
            vm.state.step shouldBe ShortenStep.Form()

            vm.onEvent(ShortenEvent.ServiceChosen(SMARTLNKS))
            settle()
            vm.onEvent(ShortenEvent.HandedOff(LEMON))
            type(vm, "https://example.net/")
            vm.state.step shouldBe ShortenStep.Form()
            restarted().state.step shouldBe ShortenStep.Form()
        }

    @Test
    fun smartLnks_aFullPhone_offersToSaveAgain() =
        runTest(dispatcher) {
            val vm = handedOff()
            storageFull = true
            vm.onEvent(ShortenEvent.ShortLinkChanged("https://smartlnks.com/x7K"))
            settle()
            vm.onEvent(ShortenEvent.KeepShortLink)
            settle()
            vm.made.saved.shouldBeNull()

            storageFull = false
            vm.onEvent(ShortenEvent.Save)
            settle()
            vm.made.saved.shouldNotBeNull()
        }
}
