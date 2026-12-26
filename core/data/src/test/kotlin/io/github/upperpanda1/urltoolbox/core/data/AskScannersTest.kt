package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.LinkScanner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AskScannersTest {
    private val key = ApiKey.of("made-up-key")!!
    private var storedKey: StoredKey = StoredKey.Readable(key)
    private val keysRead = mutableListOf<KeyOwner>()

    /** What was asked, and when in test time. */
    private val asked = mutableListOf<Pair<Long, String>>()
    private var known: ScanAnswer = ScanAnswer.NoReport
    private var sentIn: ScanAnswer = ScanAnswer.Scanning("scan-1")

    /** The answers to "is it ready?", the last one for ever. */
    private var onTheWay: List<ScanAnswer> = listOf(ScanAnswer.Scanning("scan-1"))

    private fun TestScope.ask(): AskScanners {
        val note = { what: String, with: ApiKey ->
            with shouldBe key
            asked += currentTime to what
        }
        val scanner =
            object : LinkScanner {
                private var next = 0

                override suspend fun lookUp(
                    link: String,
                    key: ApiKey,
                ) = known.also { note("look up $link", key) }

                override suspend fun sendIn(
                    link: String,
                    key: ApiKey,
                ) = sentIn.also { note("send in $link", key) }

                override suspend fun progress(
                    id: String,
                    key: ApiKey,
                ) = onTheWay[minOf(next++, onTheWay.lastIndex)].also { note("progress $id", key) }
            }
        return AskScanners(scanner) {
            keysRead += it
            storedKey
        }
    }

    @Test
    fun lookUp_isOneQuestion() =
        runTest {
            known = report

            ask().lookUp(LINK).toList() shouldContainExactly listOf(ScanStep.Asking, ScanStep.Answered(report))

            asked.map { it.second } shouldContainExactly listOf("look up $LINK")
            keysRead shouldContainExactly listOf(KeyOwner.VIRUSTOTAL)
        }

    @Test
    fun withoutAReadableKey_nobodyIsAsked() =
        runTest {
            for (none in listOf(StoredKey.None, StoredKey.Unreadable)) {
                storedKey = none
                ask().lookUp(LINK).toList() shouldContainExactly listOf(ScanStep.Asking, ScanStep.KeyUnreadable)
                ask().haveScanned(LINK).toList() shouldContainExactly listOf(ScanStep.Asking, ScanStep.KeyUnreadable)
            }
            asked.shouldBeEmpty()
        }

    @Test
    fun haveScanned_waitsForTheResult() =
        runTest {
            onTheWay = listOf(ScanAnswer.Scanning("scan-1"), ScanAnswer.Scanning("scan-1"), report)

            ask().haveScanned(LINK).toList() shouldContainExactly
                listOf(ScanStep.Asking, ScanStep.Scanning, ScanStep.Answered(report))

            asked shouldContainExactly
                listOf(
                    0L to "send in $LINK",
                    20_000L to "progress scan-1",
                    40_000L to "progress scan-1",
                    60_000L to "progress scan-1",
                )
        }

    @Test
    fun haveScanned_refusedAtOnce_doesntWait() =
        runTest {
            for (no in listOf(ScanAnswer.LinkRefused, ScanAnswer.KeyRefused, ScanAnswer.Busy(usedUp = true))) {
                sentIn = no
                ask().haveScanned(LINK).toList() shouldContainExactly listOf(ScanStep.Asking, ScanStep.Answered(no))
            }
            currentTime shouldBe 0
        }

    /** A tunnel, a busy minute, a short failure at their end: the scan goes on all the same. */
    @Test
    fun haveScanned_troubleOnTheWay_isntTheEnd() =
        runTest {
            onTheWay =
                listOf(
                    ScanAnswer.Unreachable(timedOut = false),
                    ScanAnswer.Busy(usedUp = true),
                    ScanAnswer.ServiceDown,
                    ScanAnswer.NoReport,
                    report,
                )

            ask().haveScanned(LINK).toList().last() shouldBe ScanStep.Answered(report)
        }

    @Test
    fun haveScanned_givesUpAfterTwoMinutes_andSaysWhy() =
        runTest {
            ask().haveScanned(LINK).toList().last() shouldBe ScanStep.NotReady
            currentTime shouldBe AskScanners.LONGEST_WAIT_MS
            asked.size shouldBe 7

            onTheWay = listOf(ScanAnswer.Unreachable(timedOut = true))
            ask().haveScanned(LINK).toList().last() shouldBe
                ScanStep.Answered(ScanAnswer.Unreachable(timedOut = true))
        }

    /** "No report" is about the scan: the link may have an older one, which this must not deny. */
    @Test
    fun haveScanned_withNothingFound_isNotReady() =
        runTest {
            onTheWay = listOf(ScanAnswer.NoReport)
            ask().haveScanned(LINK).toList().last() shouldBe ScanStep.NotReady
        }

    @Test
    fun haveScanned_aRefusedKey_endsTheWait() =
        runTest {
            onTheWay = listOf(ScanAnswer.KeyRefused)

            ask().haveScanned(LINK).toList().last() shouldBe ScanStep.Answered(ScanAnswer.KeyRefused)
            asked.size shouldBe 2
        }

    /** A free key allows 4 questions a minute: a look-up, the link sent in at once, and all that follows. */
    @Test
    fun neverMoreThanFourQuestionsInAMinute() =
        runTest {
            val ask = ask()
            ask.lookUp(LINK).toList()
            ask.haveScanned(LINK).toList()

            for ((start, _) in asked) {
                withClue(start) { asked.count { it.first in start until start + 60_000 } shouldBeLessThanOrEqual 4 }
            }
        }

    @Test
    fun whoStopsListening_stopsTheQuestions() =
        runTest {
            val waiting = launch { ask().haveScanned(LINK).toList() }
            advanceTimeBy(50_000)
            waiting.cancel()
            advanceTimeBy(200_000)

            asked.size shouldBe 3
        }

    private companion object {
        const val LINK = "https://example.org/"
        val report = ScanAnswer.Report(LinkReport(0, 0, 80, null, null))
    }
}
