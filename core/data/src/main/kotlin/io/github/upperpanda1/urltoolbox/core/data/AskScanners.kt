package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.LinkScanner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow

sealed interface ScanStep {
    data object Asking : ScanStep

    /** The link was sent in, and the scanners are at work. */
    data object Scanning : ScanStep

    /** They still were after [AskScanners.LONGEST_WAIT_MS]. */
    data object NotReady : ScanStep

    /** There is no key, or it can't be read any more. Nothing was sent. */
    data object KeyUnreadable : ScanStep

    /** The last step but for [ScanAnswer.Scanning], which never gets here. */
    data class Answered(
        val answer: ScanAnswer,
    ) : ScanStep
}

/**
 * Asks VirusTotal about a link with the person's own key, which is read right before (M6 plan, Task 3). Both functions
 * begin when they are collected, and stop asking when that ends.
 */
class AskScanners(
    private val scanner: LinkScanner,
    private val readKey: suspend (KeyOwner) -> StoredKey,
) {
    /** What is known about [link], with one question. */
    fun lookUp(link: String): Flow<ScanStep> = asking { key -> emit(ScanStep.Answered(scanner.lookUp(link, key))) }

    /** Has [link] scanned and waits for the result. */
    fun haveScanned(link: String): Flow<ScanStep> =
        asking { key ->
            when (val answer = scanner.sendIn(link, key)) {
                is ScanAnswer.Scanning -> {
                    emit(ScanStep.Scanning)
                    emit(result(answer.id, key))
                }
                else -> emit(ScanStep.Answered(answer))
            }
        }

    private fun asking(ask: suspend FlowCollector<ScanStep>.(ApiKey) -> Unit): Flow<ScanStep> =
        flow {
            emit(ScanStep.Asking)
            when (val stored = readKey(KeyOwner.VIRUSTOTAL)) {
                is StoredKey.Readable -> ask(stored.key)
                StoredKey.Unreadable, StoredKey.None -> emit(ScanStep.KeyUnreadable)
            }
        }

    /**
     * Asks again every [PAUSE_MS], so with a look-up before it never more than the 4 questions a minute a free key
     * allows. A dropped connection on the way, or a moment without an answer, isn't the end of the scan.
     */
    private suspend fun result(
        id: String,
        key: ApiKey,
    ): ScanStep {
        var last: ScanAnswer = ScanAnswer.Scanning(id)
        repeat(QUESTIONS) {
            delay(PAUSE_MS)
            last = scanner.progress(id, key)
            when (last) {
                is ScanAnswer.Report, ScanAnswer.KeyRefused, ScanAnswer.LinkRefused -> return ScanStep.Answered(last)
                else -> Unit
            }
        }
        // "No report" is about this scan, not about the link: there may be one from an earlier scan.
        val without = last is ScanAnswer.Scanning || last == ScanAnswer.NoReport
        return if (without) ScanStep.NotReady else ScanStep.Answered(last)
    }

    companion object {
        private const val PAUSE_MS = 20_000L
        private const val QUESTIONS = 6
        const val LONGEST_WAIT_MS = PAUSE_MS * QUESTIONS
    }
}
