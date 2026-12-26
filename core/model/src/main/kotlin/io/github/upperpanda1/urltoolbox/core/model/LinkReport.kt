package io.github.upperpanda1.urltoolbox.core.model

import java.time.Instant

/**
 * What a service that asks many security scanners knows about a link.
 *
 * @property harmful how many call the link harmful.
 * @property suspicious how many aren't sure about it.
 * @property scanners how many gave an answer, whatever it was.
 * @property scannedAt when they did, or null when the service doesn't say.
 * @property page the report on the service's website, or null when its address isn't known.
 */
data class LinkReport(
    val harmful: Int,
    val suspicious: Int,
    val scanners: Int,
    val scannedAt: Instant?,
    val page: String?,
) {
    val flagged: Int get() = harmful + suspicious
}

sealed interface ScanAnswer {
    data class Report(
        val report: LinkReport,
    ) : ScanAnswer

    /** The service doesn't know the link. */
    data object NoReport : ScanAnswer

    /** The scanners are at work. [id] is what to ask for again. */
    data class Scanning(
        val id: String,
    ) : ScanAnswer

    data object KeyRefused : ScanAnswer

    /** Too many questions, or [usedUp]: more than the key allows in a minute, a day or a month; it doesn't say which. */
    data class Busy(
        val usedUp: Boolean,
    ) : ScanAnswer

    data object LinkRefused : ScanAnswer

    /** No answer of the service: an error of its own, a login page, someone else. */
    data object ServiceDown : ScanAnswer

    data class Unreachable(
        val timedOut: Boolean,
    ) : ScanAnswer
}

/** A service that asks many security scanners about a link. Each function is one request. */
interface LinkScanner {
    /** What is known about [link]. */
    suspend fun lookUp(
        link: String,
        key: ApiKey,
    ): ScanAnswer

    /** Has [link] scanned now: [ScanAnswer.Scanning], unless something is in the way. */
    suspend fun sendIn(
        link: String,
        key: ApiKey,
    ): ScanAnswer

    /** How the scan [id] is getting on. */
    suspend fun progress(
        id: String,
        key: ApiKey,
    ): ScanAnswer
}
