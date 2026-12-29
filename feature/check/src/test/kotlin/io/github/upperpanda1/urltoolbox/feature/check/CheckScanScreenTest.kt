package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties.LiveRegion
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.upperpanda1.urltoolbox.core.data.ScanStep
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone

/** The words and keys of the card VirusTotal, state by state (ui-build-plan.md §11.4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class CheckScanScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }
    private val events = mutableListOf<CheckEvent>()
    private val opened = mutableListOf<String>()
    private var keysOpened = 0
    private var state by mutableStateOf(CheckUiState())
    private val zone = TimeZone.getDefault()

    @Before
    fun setUp() {
        initOkHttpForTests()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dhaka"))
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                CheckScreen(state, events::add, {}, { opened.add(it) }, {}, {}, { keysOpened++ }, {})
            }
        }
    }

    @After
    fun tearDown() = TimeZone.setDefault(zone)

    private fun show(
        scan: ScanUi,
        link: String = LINK,
        trace: TraceState = TraceState.Idle,
    ) {
        state = CheckUiState(link, CheckResult.Checked(engine.inspectAll(link)), trace, scan = scan)
        compose.waitForIdle()
    }

    private fun asked(
        step: ScanStep,
        link: String = LINK,
    ) = Asked(link, step, ((step as? ScanStep.Answered)?.answer as? ScanAnswer.Report)?.report)

    private fun answered(answer: ScanAnswer) = ScanUi(true, asked(ScanStep.Answered(answer)))

    private fun reads(vararg words: String) =
        words.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }

    private fun hasNot(vararg words: String) = words.forEach { compose.onNodeWithText(it).assertDoesNotExist() }

    private fun isSaid(words: String) =
        compose
            .onNode(hasText(words) and SemanticsMatcher.expectValue(LiveRegion, LiveRegionMode.Polite))
            .assertExists()

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun beforeTheKeysAreRead_thereIsNoCard() {
        show(ScanUi(hasKey = null))
        hasNot("VirusTotal")
    }

    @Test
    fun withoutAKey_itIsOneLine_thatLeadsToTheKeys() {
        show(ScanUi(hasKey = false))
        reads("VirusTotal")
        hasNot("Add key", LOOK_UP)

        compose.onNodeWithContentDescription("Show VirusTotal").performScrollTo().performClick()
        reads("Asks dozens of scanners whether they know this link.", "Needs your own free key.")
        tap("Add key")
        keysOpened shouldBe 1

        // Folded again, a new key still opens it: that is what it was added for.
        compose.onNodeWithContentDescription("Hide VirusTotal").performScrollTo().performClick()
        show(ScanUi(hasKey = true))
        reads(LOOK_UP)
    }

    @Test
    fun ready_warnsBeforeTheTap() {
        show(ScanUi(hasKey = true))
        reads("Asks dozens of scanners whether they know this link.", PUBLIC)
        tap(LOOK_UP)
        events shouldContainExactly listOf(CheckEvent.LookUpRequested)
    }

    @Test
    fun aShortLink_isTracedFirst() {
        show(ScanUi(hasKey = true), link = SHORT)
        reads("This is a short link. Trace it first to ask about the page behind it.", PUBLIC, LOOK_UP)

        val hops = listOf(Hop(SHORT, 301, LeftBy.REDIRECT), Hop(LINK, 200))
        val traced = TraceState.Done(TraceResult(hops, TraceStop.Destination).assess(engine), false)
        show(ScanUi(hasKey = true), SHORT, traced)
        reads("Asks dozens of scanners whether they know this link.")
    }

    @Test
    fun askingAndScanning_canBeStopped() {
        for ((step, words) in listOf(
            ScanStep.Asking to "Asking virustotal.com…",
            ScanStep.Scanning to "virustotal.com is scanning…",
        )) {
            events.clear()
            show(ScanUi(true, asked(step)))
            reads(words)
            isSaid(words)
            hasNot(LOOK_UP)
            tap("Cancel")
            events shouldContainExactly listOf(CheckEvent.ScanCancelled)
        }
    }

    @Test
    fun flagged_changesTheVerdict_andSaysWhy() {
        show(ScanUi(hasKey = true))
        reads("Looks okay")
        show(answered(report(5, 2)))

        reads("Danger", "Scanners flag this link", "7 of 80 scanners on VirusTotal flag it.")
        reads("7 of 80 scanners flag it.", "Scanned December 24, 2026")
        tap("See the report")
        opened shouldContainExactly listOf("https://www.virustotal.com/gui/url/abc")
        tap("Scan again")
        events shouldContainExactly listOf(CheckEvent.ScanRequested)
    }

    /** While it is scanned again, or when that fails, what was found before still counts. */
    @Test
    fun scannedAgain_theVerdictStays() {
        val known = report(5, 2).report
        for (step in listOf(ScanStep.Scanning, ScanStep.NotReady, ScanStep.Answered(ScanAnswer.ServiceDown))) {
            show(ScanUi(true, Asked(LINK, step, known)))
            reads("Danger", "Scanners flag this link")
        }
    }

    @Test
    fun oneOrNone_haveTheirOwnWords() {
        show(answered(report(1)))
        reads("Careful", "One scanner flags this link", "1 of 80 scanners flags it.")
        show(answered(report(0)))
        reads("Looks okay", "None of 80 scanners flags it. New phishing pages are often not known yet.")
        hasNot("Why")
    }

    @Test
    fun noReport_offersAScan() {
        show(answered(ScanAnswer.NoReport))
        reads("VirusTotal has no report on this link.", "A scan visits the page and can take a few minutes.")
        tap("Have it scanned")
        events shouldContainExactly listOf(CheckEvent.ScanRequested)
    }

    @Test
    fun trouble_isSaid_andCanBeTriedAgain() {
        val words =
            mapOf(
                ScanStep.NotReady to "The scan isn't ready yet. Look again later.",
                ScanStep.Answered(ScanAnswer.Unreachable(false)) to
                    "We couldn't reach virustotal.com. Check your connection.",
                ScanStep.Answered(ScanAnswer.Unreachable(true)) to
                    "virustotal.com took too long to answer. Try again.",
                ScanStep.Answered(ScanAnswer.ServiceDown) to
                    "virustotal.com isn't working right now. Try again later.",
            )
        for ((step, said) in words) {
            show(ScanUi(true, asked(step)))
            reads(said, LOOK_UP)
            isSaid(said)
        }
        show(answered(ScanAnswer.LinkRefused))
        reads("VirusTotal can't check this link")
        hasNot(LOOK_UP)
    }

    @Test
    fun aProblemWithTheKey_leadsToTheKeys() {
        show(answered(ScanAnswer.KeyRefused))
        reads("VirusTotal didn't accept your key", "It may be mistyped or deleted.", LOOK_UP)
        tap("Change key")
        show(ScanUi(true, asked(ScanStep.KeyUnreadable)))
        reads("The key for virustotal.com can't be read any more", "Nothing was sent. Add the key again.")
        hasNot(LOOK_UP)
        tap("Add key")
        keysOpened shouldBe 2
    }

    @Test
    fun aRest_standsInTheKeysPlace() {
        val minute = ScanRest(Instant.parse("2026-12-26T10:01:00Z"), today = false)
        val day = ScanRest(Instant.parse("2026-12-27T00:00:00Z"), today = true)
        show(ScanUi(true, rest = minute))
        reads("Too many questions at once", "A free key allows 4 a minute.")
        hasNot(LOOK_UP, PUBLIC)
        show(ScanUi(true, rest = day))
        reads("Today's questions are used up", "A free key allows 500 a day. It starts again at 6:00 AM.")
        hasNot(LOOK_UP)

        show(answered(report(7)).copy(rest = minute))
        reads("7 of 80 scanners flag it.", "See the report", "Too many questions at once")
        hasNot("Scan again")
        show(answered(ScanAnswer.NoReport).copy(rest = minute))
        reads("VirusTotal has no report on this link.", "Too many questions at once")
        hasNot("Have it scanned")
    }

    @Test
    fun aResultForAnotherLink_isntShown() {
        val other = "https://example.net/"
        val scan = ScanUi(true, asked(ScanStep.Answered(report(7)), other))
        show(scan)
        reads("Looks okay", LOOK_UP)
        hasNot("7 of 80 scanners flag it.")
    }

    @Test
    fun aFlaggedShortLink_afterATrace_isStillADanger() {
        val hops = listOf(Hop(SHORT, 301, LeftBy.REDIRECT), Hop(LINK, 200))
        val traced = TraceState.Done(TraceResult(hops, TraceStop.Destination).assess(engine), false)
        show(ScanUi(true, foundReport = report(7).report), SHORT, traced)

        reads("Danger", "Scanners flag the link you checked", "7 of 80 scanners on VirusTotal flag the one on bit.ly.")
        reads("Asks dozens of scanners whether they know this link.", LOOK_UP)
    }

    @Test
    fun aLinkThatLeadsHome_hasNoCard() {
        val nas = "https://nas.example.net/"
        val stop = TraceStop.PrivateAddress("nas.example.net")
        val blocked = TraceResult(listOf(Hop(nas, null)), stop).assess(engine)
        show(ScanUi(hasKey = true), nas)
        reads("VirusTotal")
        show(ScanUi(hasKey = true), nas, TraceState.Done(blocked, false))
        hasNot("VirusTotal")
    }

    @Test
    fun whereNothingCanBeAsked_thereIsNoCard() {
        for (link in listOf("http://192.168.1.1/", "mailto:ada@example.com")) {
            show(ScanUi(hasKey = true), link)
            hasNot("VirusTotal")
        }
        events.shouldBeEmpty()
    }

    /**
     * For a moment after a trace or another link, what is known of the Library is about the link before. It must not put
     * that one's warning, its card or "Save" beside the new link.
     */
    @Test
    fun whatIsKnownOfAnotherLink_isNotSaidOfThisOne() {
        show(ScanUi(hasKey = false))
        state = state.copy(kept = KeptState("https://example.org/other", itemId = 1, verdict = Verdict.DANGER))

        compose.onNodeWithText("Looks okay").assertExists()
        compose.onNodeWithText("Saved to Library").assertDoesNotExist()

        state = state.copy(kept = KeptState("https://example.org/other"))
        compose.onNodeWithText("Not saved").assertDoesNotExist()

        state = state.copy(kept = KeptState(LINK, itemId = 1, verdict = Verdict.DANGER))
        compose.onNodeWithText("An earlier check found this.", substring = true).assertExists()
        compose.onNodeWithText("Saved to Library").assertExists()
    }

    private companion object {
        const val LINK = "https://shop.example.co.uk/deal"
        const val SHORT = "https://bit.ly/3xYz"
        const val LOOK_UP = "Look up on virustotal.com"
        const val PUBLIC =
            "VirusTotal keeps the link and others can see it. " +
                "Don't ask about links meant only for you, like a password reset."
    }
}
