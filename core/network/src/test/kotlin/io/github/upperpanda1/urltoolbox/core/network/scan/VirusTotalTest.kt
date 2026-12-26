package io.github.upperpanda1.urltoolbox.core.network.scan

import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.LinkScanner
import io.github.upperpanda1.urltoolbox.core.model.ScanAnswer
import io.github.upperpanda1.urltoolbox.core.network.shorten.ServiceServer
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64

/** The answers are the ones in VirusTotal's documentation, read 2026-12-26 (M6 plan, F2 to F6). */
class VirusTotalTest {
    @get:Rule
    val service = ServiceServer()

    private val key = checkNotNull(ApiKey.of("made-up-key-1"))
    private val scanner: LinkScanner by lazy { VirusTotal({ service.client() }, Clock.fixed(NOW, ZoneOffset.UTC)) }

    private fun lookUp(link: String = LINK) = runBlocking { scanner.lookUp(link, key) }

    private fun sendIn(link: String = LINK) = runBlocking { scanner.sendIn(link, key) }

    private fun progress(id: String = SCAN) = runBlocking { scanner.progress(id, key) }

    private fun report(
        stats: String = """{"harmless":64,"malicious":5,"suspicious":2,"timeout":3,"undetected":9}""",
        date: String = "1591715484",
        id: String = SHA,
        more: String = "",
    ) = """{"data":{"attributes":{$more"last_analysis_date":$date,"last_analysis_stats":$stats},""" +
        """"id":"$id","type":"url"}}"""

    private fun scan(
        status: String,
        stats: String = """{"harmless":7,"malicious":0,"suspicious":0,"timeout":0,"undetected":1}""",
        id: String = SCAN,
    ) = """{"data":{"attributes":{"date":1591715484,"results":{},"stats":$stats,"status":"$status"},""" +
        """"id":"$id","type":"analysis"}}"""

    private fun error(code: String) = """{"error":{"code":"$code","message":"Some words"}}"""

    // What is sent

    @Test
    fun lookUp_asksForTheLinkInBase64_withTheKeyInItsHeaderOnly() {
        service.answer(200, report())

        lookUp()

        val sent = service.sent()
        sent.method shouldBe "GET"
        sent.url.toString() shouldBe "https://www.virustotal.com/api/v3/urls/aHR0cHM6Ly9leGFtcGxlLm9yZy9wP2E9MQ"
        sent.headers["x-apikey"] shouldBe "made-up-key-1"
        sent.headers["User-Agent"] shouldBe "URL Toolbox (Android)"
        sent.headers["Authorization"].shouldBeNull()
        sent.headers["Cookie"].shouldBeNull()
        sent.body?.size ?: 0 shouldBe 0
        service.contacted shouldContainExactly listOf("www.virustotal.com")
        service.server.requestCount shouldBe 1
    }

    /** Lengths that would need none, one and two "=", and letters that give "-" and "_". */
    @Test
    fun lookUp_everyLink_canBeReadBackFromTheAddress() {
        for (link in listOf(
            "https://a.example/",
            "https://ab.example/",
            "https://abc.example/",
            "https://a.example/?>>>???~~~",
            "https://a.example/ü",
        )) {
            service.answer(404, error("NotFoundError"))
            lookUp(link)
            val id =
                service
                    .sent()
                    .url.pathSegments
                    .last()
            withClue("$link $id") {
                id.all { it.isLetterOrDigit() || it == '-' || it == '_' } shouldBe true
                String(Base64.getUrlDecoder().decode(id)).replace("%C3%BC", "ü").replace("%3E", ">") shouldBe link
            }
        }
    }

    @Test
    fun sendIn_postsTheLinkAsAForm() {
        service.answer(200, """{"data":{"type":"analysis","id":"$SCAN"}}""")

        sendIn("https://example.org/p?a=1&b=ü c") shouldBe ScanAnswer.Scanning(SCAN)

        val sent = service.sent()
        sent.method shouldBe "POST"
        sent.url.toString() shouldBe "https://www.virustotal.com/api/v3/urls"
        sent.headers["Content-Type"] shouldBe "application/x-www-form-urlencoded"
        sent.headers["x-apikey"] shouldBe "made-up-key-1"
        sent.body?.utf8() shouldBe "url=https%3A%2F%2Fexample.org%2Fp%3Fa%3D1%26b%3D%25C3%25BC%2520c"
    }

    @Test
    fun progress_asksForTheScan() {
        service.answer(200, scan("queued"))

        progress()

        val sent = service.sent()
        sent.method shouldBe "GET"
        sent.url.toString() shouldBe "https://www.virustotal.com/api/v3/analyses/$SCAN"
        sent.headers["x-apikey"] shouldBe "made-up-key-1"
    }

    /** Phishing mails put the reader's address after "#"; a name and password can stand before the host. */
    @Test
    fun whatIsPersonalInALink_staysHere() {
        for (link in listOf(
            "https://example.org/p?a=1#my.address@example.com",
            "https://me:secret@example.org/p?a=1",
            "https://me@example.org/p?a=1#x",
        )) {
            service.answer(404, error("NotFoundError"))
            lookUp(link)
            withClue(link) {
                service
                    .sent()
                    .url.pathSegments
                    .last() shouldBe "aHR0cHM6Ly9leGFtcGxlLm9yZy9wP2E9MQ"
            }
            service.answer(200, """{"data":{"id":"$SCAN"}}""")
            sendIn(link)
            withClue(link) { service.sent().body?.utf8() shouldBe "url=https%3A%2F%2Fexample.org%2Fp%3Fa%3D1" }
        }
    }

    @Test
    fun whatIsNoWebLink_isntSent() {
        for (link in listOf("", "mailto:me@example.org", "javascript:alert(1)", "example.org")) {
            lookUp(link) shouldBe ScanAnswer.LinkRefused
            sendIn(link) shouldBe ScanAnswer.LinkRefused
        }
        service.contacted.shouldBeEmpty()
    }

    // Reports

    @Test
    fun aReport_countsTheScannersThatAnswered() {
        service.answer(200, report())

        lookUp() shouldBe
            ScanAnswer.Report(
                LinkReport(
                    harmful = 5,
                    suspicious = 2,
                    scanners = 80,
                    scannedAt = Instant.ofEpochSecond(1_591_715_484),
                    page = "https://www.virustotal.com/gui/url/$SHA",
                ),
            )
    }

    /** As long as a real one: every scanner written out, and the page's links and headers. */
    @Test
    fun aLongReport_isRead() {
        val scanners =
            (1..95).joinToString {
                """"Scanner $it":{"category":"harmless","engine_name":"Scanner $it","result":"clean"}"""
            }
        val links = (1..4_000).joinToString { """"https://example.org/$it/[{"""" }
        val more = """"last_analysis_results":{$scanners},"outgoing_links":[$links],"""
        service.answer(200, report(more = more))

        lookUp().shouldBeInstanceOf<ScanAnswer.Report>().report.scanners shouldBe 80
    }

    @Test
    fun aReportThatNeverEnds_isNoAnswer() {
        service.answer(200, report(more = """"x":"${"a".repeat(1_100_000)}","""))

        lookUp() shouldBe ScanAnswer.ServiceDown
    }

    @Test
    fun aReportWithoutAnyScanner_isNone() {
        val nobody = """{"harmless":0,"malicious":0,"suspicious":0,"timeout":4,"undetected":0}"""
        for (body in listOf(report(nobody), report("{}"), """{"data":{"attributes":{},"id":"$SHA"}}""")) {
            service.answer(200, body)
            withClue(body) { lookUp() shouldBe ScanAnswer.NoReport }
        }
    }

    @Test
    fun strangeNumbers_makeItNoAnswer() {
        for (stats in listOf(
            """{"harmless":-1,"malicious":2}""",
            """{"harmless":"many","malicious":2}""",
            """{"harmless":3,"malicious":1.5}""",
            """{"harmless":99999999999,"malicious":2}""",
            """{"harmless":2000000000,"malicious":2000000000}""",
            """{"harmless":[],"malicious":2}""",
        )) {
            service.answer(200, report(stats))
            withClue(stats) { lookUp() shouldBe ScanAnswer.ServiceDown }
        }
    }

    @Test
    fun aDateThatCantBe_isLeftOut() {
        for (date in listOf("null", "\"yesterday\"", "0", "-5", "99999999999999999", "${NOW.epochSecond + 86_401}")) {
            service.answer(200, report(date = date))
            withClue(date) {
                lookUp()
                    .shouldBeInstanceOf<ScanAnswer.Report>()
                    .report.scannedAt
                    .shouldBeNull()
            }
        }
        // A phone's clock may be a little slow.
        service.answer(200, report(date = "${NOW.epochSecond + 3_600}"))
        lookUp()
            .shouldBeInstanceOf<ScanAnswer.Report>()
            .report.scannedAt
            .shouldNotBeNull()
    }

    @Test
    fun aReportsPage_isOnlyMadeFromAProperId() {
        for (id in listOf("", "../../evil", "${SHA}0", SHA.dropLast(1), "g" + SHA.drop(1), "https://evil.example/")) {
            service.answer(200, report(id = id))
            withClue(id) {
                lookUp()
                    .shouldBeInstanceOf<ScanAnswer.Report>()
                    .report.page
                    .shouldBeNull()
            }
        }
    }

    // A scan

    @Test
    fun aScan_isWaitedForUntilItIsCompleted() {
        for (status in listOf("queued", "in-progress")) {
            service.answer(200, scan(status))
            progress() shouldBe ScanAnswer.Scanning(SCAN)
        }
        service.answer(200, scan("completed"))
        progress() shouldBe
            ScanAnswer.Report(
                LinkReport(0, 0, 8, Instant.ofEpochSecond(1_591_715_484), "https://www.virustotal.com/gui/url/$SHA"),
            )
    }

    @Test
    fun aScanWithAnotherKindOfId_hasNoPage() {
        service.answer(200, scan("completed", id = "abc"))

        progress()
            .shouldBeInstanceOf<ScanAnswer.Report>()
            .report.page
            .shouldBeNull()
    }

    @Test
    fun aScanNobodyAnswered_isNoReport() {
        service.answer(200, scan("completed", stats = "{}"))

        progress() shouldBe ScanAnswer.NoReport
    }

    @Test
    fun aStatusNobodyKnows_isNoAnswer() {
        service.answer(200, scan("lost"))

        progress() shouldBe ScanAnswer.ServiceDown
    }

    /** The id becomes part of an address, so it has to be one. */
    @Test
    fun aStrangeScanId_isntUsed() {
        for (id in listOf("", "../users/me", "a b", "a?b", "a".repeat(201))) {
            service.answer(200, """{"data":{"id":"$id"}}""")
            withClue(id) { sendIn() shouldBe ScanAnswer.ServiceDown }
        }
        service.answer(200, """{"data":{"id":"aZ09_-="}}""")
        sendIn() shouldBe ScanAnswer.Scanning("aZ09_-=")
    }

    // Everything else

    @Test
    fun errors_areToldApart() {
        val expected =
            mapOf(
                (400 to "InvalidArgumentError") to ScanAnswer.LinkRefused,
                (400 to "BadRequestError") to ScanAnswer.LinkRefused,
                (400 to "NotAvailableYet") to ScanAnswer.ServiceDown,
                (401 to "WrongCredentialsError") to ScanAnswer.KeyRefused,
                (401 to "AuthenticationRequiredError") to ScanAnswer.KeyRefused,
                (401 to "UserNotActiveError") to ScanAnswer.KeyRefused,
                (403 to "ForbiddenError") to ScanAnswer.KeyRefused,
                (404 to "NotFoundError") to ScanAnswer.NoReport,
                (429 to "QuotaExceededError") to ScanAnswer.Busy(usedUp = true),
                (429 to "TooManyRequestsError") to ScanAnswer.Busy(usedUp = false),
                (503 to "TransientError") to ScanAnswer.ServiceDown,
                (504 to "DeadlineExceededError") to ScanAnswer.ServiceDown,
            )
        for ((said, means) in expected) {
            service.answer(said.first, error(said.second))
            withClue(said) { lookUp() shouldBe means }
        }
    }

    /** A hotel's login page, a firewall: not VirusTotal, so it says nothing about the key or the link. */
    @Test
    fun aWebPage_isNoAnswer() {
        for (code in listOf(200, 400, 401, 403, 404, 500)) {
            service.answer(code, "<html>Welcome to the hotel</html>")
            withClue(code) { lookUp() shouldBe ScanAnswer.ServiceDown }
        }
        service.answer(429, "slow down")
        lookUp() shouldBe ScanAnswer.Busy(usedUp = false)
    }

    @Test
    fun aRedirect_isntFollowed() {
        service.answer(302, "", "Location" to "https://spoo.me/")

        lookUp() shouldBe ScanAnswer.ServiceDown

        service.server.requestCount shouldBe 1
        service.contacted shouldContainExactly listOf("www.virustotal.com")
    }

    @Test
    fun noConnection_aSlowOne_andOneThatIsntTheirs() {
        service.addresses = listOf(ServiceServer.nowhere)
        lookUp() shouldBe ScanAnswer.Unreachable(timedOut = false)
        service.addresses = listOf(ServiceServer.here)
        val slow = VirusTotal({ service.client(partMillis = 300, callMillis = 300) }, Clock.systemUTC())
        runBlocking { slow.lookUp(LINK, key) } shouldBe ScanAnswer.Unreachable(timedOut = true)
        val other = VirusTotal({ service.client(trusted = false) }, Clock.systemUTC())
        runBlocking { other.lookUp(LINK, key) } shouldBe ScanAnswer.ServiceDown
    }

    @Test
    fun whateverComesBack_nothingIsThrown() {
        val pieces =
            Arb.element(
                report(),
                scan("completed"),
                error("NotFoundError"),
                "{",
                "[1]",
                "null",
                """{"data":1}""",
            )
        runBlocking {
            checkAll(
                150,
                pieces,
                Arb.int(0..200),
                Arb.string(0..5),
                Arb.element(200, 400, 404, 429),
            ) { body, cut, odd, code ->
                service.answer(code, body.take(cut) + odd + body.drop(cut + 1))
                scanner.lookUp(LINK, key).toString() shouldNotContain "made-up"
                service.answer(code, body.take(cut) + odd + body.drop(cut + 1))
                scanner.progress(SCAN, key)
            }
        }
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-26T12:00:00Z")
        const val LINK = "https://example.org/p?a=1"
        const val SHA = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        const val SCAN = "u-$SHA-1591715484"
    }
}
