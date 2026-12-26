package io.github.upperpanda1.urltoolbox.core.network.scan

import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.LinkScanner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.network.jsonObject
import io.github.upperpanda1.urltoolbox.core.network.outcomeOf
import io.github.upperpanda1.urltoolbox.core.network.shorten.ServiceHttpClient
import io.github.upperpanda1.urltoolbox.core.network.startOf
import io.github.upperpanda1.urltoolbox.core.network.text
import kotlinx.serialization.json.JsonObject
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.encodeUtf8
import java.time.Clock
import java.time.Instant

/**
 * VirusTotal's public interface, version 3, with the person's own key (M6 plan). What it is asked about may be kept
 * there and shown to others, so two parts of a link that can be personal and change nothing about the page never
 * leave: what follows "#", and a name and password in front of the host.
 *
 * @param client gives one from [ServiceHttpClient]; it is made with the first question.
 */
class VirusTotal(
    client: () -> OkHttpClient,
    private val clock: Clock,
) : LinkScanner {
    private val client by lazy(client)

    override suspend fun lookUp(
        link: String,
        key: ApiKey,
    ): ScanAnswer {
        val asked = withoutPersonalParts(link) ?: return ScanAnswer.LinkRefused
        // Their own spelling of the link's name: base64 for addresses, without "=" at the end.
        return ask(at("urls", asked.encodeUtf8().base64Url().trimEnd('=')), key) { report(it, "last_analysis_stats") }
    }

    override suspend fun sendIn(
        link: String,
        key: ApiKey,
    ): ScanAnswer {
        val asked = withoutPersonalParts(link) ?: return ScanAnswer.LinkRefused
        val form = FormBody.Builder().add("url", asked).build()
        return ask(at("urls").post(form), key) { data ->
            data["id"].text()?.takeIf(scanId::matches)?.let(ScanAnswer::Scanning)
        }
    }

    override suspend fun progress(
        id: String,
        key: ApiKey,
    ): ScanAnswer =
        ask(at("analyses", id), key) { data ->
            when ((data["attributes"] as? JsonObject)?.get("status").text()) {
                "queued", "in-progress" -> ScanAnswer.Scanning(id)
                "completed" -> report(data, "stats")
                else -> null
            }
        }

    private fun at(vararg path: String): Request.Builder =
        Request.Builder().url(path.fold(api.newBuilder(), HttpUrl.Builder::addPathSegment).build())

    private suspend fun ask(
        request: Request.Builder,
        key: ApiKey,
        read: (data: JsonObject) -> ScanAnswer?,
    ): ScanAnswer =
        client.outcomeOf(
            request.header("User-Agent", ServiceHttpClient.USER_AGENT).header("x-apikey", key.secret).build(),
            notTheirs = ScanAnswer.ServiceDown,
            unreachable = ScanAnswer::Unreachable,
        ) { response ->
            val answer = jsonObject(response.startOf(MAX_BODY_BYTES))
            val said =
                if (response.code == OK) {
                    (answer?.get("data") as? JsonObject)?.let(read)
                } else {
                    problem(response.code, (answer?.get("error") as? JsonObject)?.get("code").text())
                }
            said ?: ScanAnswer.ServiceDown
        }

    /** @param code VirusTotal's own word for it; null when the answer isn't theirs, such as a hotel's login page. */
    private fun problem(
        status: Int,
        code: String?,
    ): ScanAnswer? =
        when {
            status == TOO_MANY_REQUESTS -> ScanAnswer.Busy(usedUp = code == "QuotaExceededError")
            // "Not available yet" is a 400, too, but says nothing against the link.
            code == null || code == "NotAvailableYet" -> null
            status == BAD_REQUEST -> ScanAnswer.LinkRefused
            status == UNAUTHORIZED || status == FORBIDDEN -> ScanAnswer.KeyRefused
            status == NOT_FOUND -> ScanAnswer.NoReport
            else -> null
        }

    /** A report on a link and a finished scan are alike but for the names of two fields. */
    private fun report(
        data: JsonObject,
        statsName: String,
    ): ScanAnswer? {
        val attributes = data["attributes"] as? JsonObject
        val stats = attributes?.get(statsName) as? JsonObject ?: JsonObject(emptyMap())
        // Those that timed out gave no answer, so they aren't counted.
        val counts = listOf("malicious", "suspicious", "harmless", "undetected").map { stats.count(it) ?: return null }
        val (harmful, suspicious) = counts
        val seconds = (attributes?.get("last_analysis_date") ?: attributes?.get("date")).text()?.toLongOrNull()
        val report = LinkReport(harmful, suspicious, counts.sum(), seconds?.let(::pastTime), page(data["id"].text()))
        return if (report.scanners == 0) ScanAnswer.NoReport else ScanAnswer.Report(report)
    }

    /** Zero when there is no such number, null when there is one that can't be. */
    private fun JsonObject.count(name: String): Int? {
        val written = this[name] ?: return 0
        return written.text()?.toIntOrNull()?.takeIf { it in 0..MOST_SCANNERS }
    }

    /** Null for a time that hasn't come yet, give or take a day for a phone whose clock is wrong. */
    private fun pastTime(seconds: Long): Instant? =
        if (seconds in 1..clock.instant().epochSecond + A_DAY) Instant.ofEpochSecond(seconds) else null

    /** A report's id is the link's fingerprint; a scan's id has it in the middle. */
    private fun page(id: String?): String? =
        id
            ?.let { reportId.matchEntire(it) ?: scanOfReport.matchEntire(it) }
            ?.let { "https://www.virustotal.com/gui/url/${it.groupValues[1]}" }

    private fun withoutPersonalParts(link: String): String? =
        link
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.username("")
            ?.password("")
            ?.fragment(null)
            ?.build()
            ?.toString()

    private companion object {
        val api = "https://www.virustotal.com/api/v3".toHttpUrl()
        val reportId = Regex("([0-9a-f]{64})")
        val scanOfReport = Regex("u-([0-9a-f]{64})-\\d+")
        val scanId = Regex("[A-Za-z0-9_=-]{1,200}")

        /** A report also lists the page's links and headers; past this it isn't one. */
        const val MAX_BODY_BYTES = 1_048_576L
        const val MOST_SCANNERS = 10_000
        const val A_DAY = 86_400L
        const val OK = 200
        const val BAD_REQUEST = 400
        const val UNAUTHORIZED = 401
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val TOO_MANY_REQUESTS = 429
    }
}
