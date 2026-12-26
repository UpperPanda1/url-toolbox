package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.data.AskScanners
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SecretBox
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.LinkScanner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import java.io.File
import java.time.Clock
import java.time.Instant

/** VirusTotal without VirusTotal: answers what it is told to, and keeps what it was asked. */
internal class MadeUpScanners : LinkScanner {
    val asked = mutableListOf<String>()
    var known: ScanAnswer = ScanAnswer.NoReport
    var sentIn: ScanAnswer = ScanAnswer.Scanning("scan-1")
    var result: ScanAnswer = ScanAnswer.Scanning("scan-1")

    /** With one, no answer comes before it is completed. */
    var hold: CompletableDeferred<Unit>? = null

    private suspend fun answer(
        question: String,
        answer: ScanAnswer,
    ): ScanAnswer {
        asked += question
        hold?.await()
        return answer
    }

    override suspend fun lookUp(
        link: String,
        key: ApiKey,
    ) = answer("look up $link", known)

    override suspend fun sendIn(
        link: String,
        key: ApiKey,
    ) = answer("send in $link", sentIn)

    override suspend fun progress(
        id: String,
        key: ApiKey,
    ) = answer("progress $id", result)

    fun scan(
        keys: ApiKeyStore,
        clock: Clock = Clock.systemUTC(),
    ) = LinkScan(AskScanners(this, keys::read), keys, clock)
}

/** Turns the letters round, which is no secret but isn't the key either. */
internal class MadeUpBox : SecretBox {
    var lost = false

    override suspend fun seal(
        plain: ByteArray,
        owner: String,
    ) = plain.reversedArray()

    override suspend fun open(
        sealed: ByteArray,
        owner: String,
    ) = if (lost) null else sealed.reversedArray()
}

internal fun keysIn(
    folder: File,
    scope: CoroutineScope,
    box: SecretBox = MadeUpBox(),
) = ApiKeyStore.of(box, scope) { folder.resolve("k.preferences_pb") }

internal fun report(
    harmful: Int,
    suspicious: Int = 0,
) = ScanAnswer.Report(
    LinkReport(
        harmful,
        suspicious,
        scanners = 80,
        scannedAt = Instant.parse("2026-12-24T10:00:00Z"),
        page = "https://www.virustotal.com/gui/url/abc",
    ),
)
