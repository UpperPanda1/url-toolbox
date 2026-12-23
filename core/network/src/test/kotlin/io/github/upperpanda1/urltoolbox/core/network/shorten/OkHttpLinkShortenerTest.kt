package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.Busy
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.EndingUnavailable
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.LinkRefused
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.Made
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.ServiceDown
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.Unreachable
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.IS_GD
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.SPOO_ME
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.TINYURL
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.V_GD
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.az
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Each service with answers recorded from its documentation (M5a plan, F1 to F6). */
class OkHttpLinkShortenerTest {
    @get:Rule
    val services = ServiceServer()

    private val shortener by lazy { services.shortener() }

    private fun shorten(
        service: ShortenerId,
        link: String = LINK,
        ending: String? = null,
        with: OkHttpLinkShortener = shortener,
    ): ShortenOutcome = runBlocking { with.shorten(service, link, ending) }

    private fun outcomeOf(
        service: ShortenerId,
        code: Int,
        body: String,
        vararg headers: Pair<String, String>,
    ): ShortenOutcome {
        services.answer(code, body, *headers)
        return shorten(service).also { services.sent() }
    }

    private fun request(
        service: ShortenerId,
        link: String = LINK,
        ending: String? = null,
    ): RecordedRequest {
        services.answer(500, "")
        shorten(service, link, ending)
        return services.sent()
    }

    private fun RecordedRequest.form(): Map<String, String> {
        val asQuery = "https://form.test/?${body?.utf8()}".toHttpUrl()
        return asQuery.queryParameterNames.associateWith { asQuery.queryParameter(it).orEmpty() }
    }

    private fun RecordedRequest.json(): Map<String, String> =
        Json.parseToJsonElement(body!!.utf8()).jsonObject.mapValues { (it.value as JsonPrimitive).content }

    // What is sent

    @Test
    fun shorten_spooMe_postsJson() {
        val request = request(SPOO_ME, ending = "lemon-tart")

        request.method shouldBe "POST"
        request.url.toString() shouldBe "https://spoo.me/api/v1/shorten"
        request.headers["Content-Type"].orEmpty().substringBefore(';') shouldBe "application/json"
        request.headers["Accept"] shouldBe "application/json"
        request.json() shouldBe mapOf("long_url" to LINK, "alias" to "lemon-tart")
    }

    @Test
    fun shorten_isGdAndVGd_postTheFormToTheirOwnHost() {
        for (service in listOf(IS_GD, V_GD)) {
            val request = request(service, ending = "lemon_tart")

            request.method shouldBe "POST"
            request.url.toString() shouldBe "https://${service.host}/create.php"
            request.form() shouldBe mapOf("format" to "json", "url" to LINK, "shorturl" to "lemon_tart")
        }
    }

    @Test
    fun shorten_tinyUrl_getsTheOldAddress() {
        val request = request(TINYURL)

        request.method shouldBe "GET"
        request.url
            .newBuilder()
            .query(null)
            .build()
            .toString() shouldBe "https://tinyurl.com/api-create.php"
        request.url.queryParameterNames shouldBe setOf("url")
        request.url.queryParameter("url") shouldBe LINK
    }

    @Test
    fun shorten_withoutAnEnding_sendsNone() {
        request(SPOO_ME).json() shouldNotContainKey "alias"
        request(IS_GD).form() shouldNotContainKey "shorturl"
    }

    /** TinyURL documents no ending for this address, so one that slips through isn't sent. */
    @Test
    fun shorten_tinyUrlWithAnEnding_doesNotSendIt() {
        request(TINYURL, ending = "lemon").url.queryParameterNames shouldBe setOf("url")
    }

    @Test
    fun shorten_everyService_saysWhoItIsAndNothingElse() {
        for (service in ShortenerId.entries) {
            withClue(service) {
                val headers = request(service).headers
                headers["User-Agent"] shouldBe "URL Toolbox (Android)"
                headers["Cookie"].shouldBeNull()
                headers["Referer"].shouldBeNull()
                headers["Origin"].shouldBeNull()
                headers["Authorization"].shouldBeNull()
            }
        }
        services.contacted.distinct() shouldContainExactly ShortenerId.entries.map { it.host }
    }

    /** Review focus 4: the service gets the link character for character. */
    @Test
    fun shorten_hostileLinks_arriveUnchanged() {
        val piece =
            Arb.element(
                "&",
                "=",
                "#",
                "%",
                "%2F",
                "%zz",
                "+",
                " ",
                "?",
                "\"",
                "\\",
                "\u00FC",
                "\u4F60",
                "\uD83C\uDF4B",
                "url=",
                "a",
            )
        runBlocking {
            checkAll(25, Arb.list(piece, 0..12), Arb.string(0..8, Codepoint.az())) { pieces, tail ->
                val link = "https://example.org/" + pieces.joinToString("") + tail
                request(SPOO_ME, link).json()["long_url"] shouldBe link
                request(IS_GD, link).form()["url"] shouldBe link
                request(TINYURL, link).url.queryParameter("url") shouldBe link
            }
        }
    }

    @Test
    fun shorten_longLink_arrivesWhole() {
        val link = "https://example.org/" + "a".repeat(5_000)

        request(IS_GD, link).form()["url"] shouldBe link
        request(SPOO_ME, link).json()["long_url"] shouldBe link
    }

    // What comes back

    @Test
    fun shorten_spooMe_everyDocumentedAnswer() {
        fun spoo(
            code: Int,
            body: String,
        ) = outcomeOf(SPOO_ME, code, body)
        spoo(201, SPOO_MADE) shouldBe Made("https://spoo.me/mylink")
        spoo(409, """{"error":"Alias already exists","code":"conflict"}""") shouldBe EndingUnavailable
        spoo(400, """{"error":"Invalid alias","code":"validation_error","field":"alias"}""") shouldBe EndingUnavailable
        spoo(400, """{"error":"Blocked URL","code":"validation_error","field":"long_url"}""") shouldBe
            LinkRefused("Blocked URL")
        spoo(403, """{"error":"Not allowed","code":"forbidden"}""") shouldBe LinkRefused("Not allowed")
        spoo(
            422,
            """{"detail":[{"loc":["body","long_url"],"msg":"Must be a valid URL","type":"value_error"}]}""",
        ) shouldBe
            LinkRefused("Must be a valid URL")
        spoo(422, """{"detail":[{"loc":["body","alias"],"msg":"Too short","type":"value_error"}]}""") shouldBe
            EndingUnavailable
        spoo(401, """{"error":"Missing credentials","code":"unauthorized"}""") shouldBe ServiceDown
        spoo(500, """{"error":"Something broke","code":"internal_error"}""") shouldBe ServiceDown
    }

    /** Their page doesn't say which status a JSON error has (F3), so every code must be understood with any of them. */
    @Test
    fun shorten_isGd_everyErrorCodeAtEveryStatus() {
        for (service in listOf(IS_GD, V_GD)) {
            for (status in listOf(200, 400, 406, 502, 503)) {
                withClue("${service.host} $status") {
                    fun gd(errorCode: Int) =
                        outcomeOf(service, status, """{ "errorcode": $errorCode, "errormessage": "Because." }""")
                    gd(1) shouldBe LinkRefused("Because.")
                    gd(2) shouldBe EndingUnavailable
                    gd(3) shouldBe Busy(null)
                    gd(4) shouldBe ServiceDown
                }
            }
        }
        outcomeOf(IS_GD, 200, """{ "shorturl": "https://is.gd/R709K6" }""") shouldBe Made("https://is.gd/R709K6")
        outcomeOf(V_GD, 200, """{ "shorturl": "https://v.gd/R709K6" }""") shouldBe Made("https://v.gd/R709K6")
    }

    @Test
    fun shorten_tinyUrl_plainText() {
        outcomeOf(TINYURL, 200, "https://tinyurl.com/2s3dxe\n") shouldBe Made("https://tinyurl.com/2s3dxe")
        outcomeOf(TINYURL, 400, "Error") shouldBe LinkRefused(null)
        outcomeOf(TINYURL, 422, "<html>Error</html>") shouldBe LinkRefused(null)
        outcomeOf(TINYURL, 200, "Error") shouldBe ServiceDown
    }

    /** An http link of the service's own is the same page; the app hands out the safe one. */
    @Test
    fun shorten_plainHttpAnswer_becomesHttps() {
        outcomeOf(TINYURL, 200, "http://tinyurl.com/2s3dxe") shouldBe Made("https://tinyurl.com/2s3dxe")
    }

    /** Review focus 1: a hotel's login page, a proxy's message or another site's link is never "your short link". */
    @Test
    fun shorten_answerThatIsNotTheirs_isNeverALink() {
        val answers =
            listOf(
                "<!DOCTYPE html><html><body>Welcome to Hotel Wi-Fi https://is.gd/abc</body></html>",
                "",
                "null",
                "[]",
                "{",
                "[".repeat(50_000),
                """{"shorturl":""",
                """{"shorturl":null,"short_url":null}""",
                """{"shorturl":{"a":1},"short_url":["x"]}""",
                """{"shorturl":"https://evil.example/abc","short_url":"https://evil.example/abc"}""",
                """{"shorturl":"https://is.gd.evil.example/a","short_url":"https://spoo.me.evil.example/a"}""",
                """{"shorturl":"https://is.gd@evil.example/a","short_url":"https://spoo.me@evil.example/a"}""",
                """{"shorturl":"https://x@is.gd/a","short_url":"https://x@spoo.me/a"}""",
                """{"shorturl":"https://is.gd:8443/a","short_url":"https://spoo.me:8443/a"}""",
                """{"shorturl":"https://is.gd/","short_url":"https://spoo.me"}""",
                """{"shorturl":"javascript:alert(1)","short_url":"javascript:alert(1)"}""",
                "https://evil.example/abc",
                "https://tinyurl.com/",
                "https://tinyurl.com/abc https://evil.example",
            )
        for (service in ShortenerId.entries) {
            for (answer in answers) {
                withClue("${service.host}: ${answer.take(60)}") { outcomeOf(service, 200, answer) shouldBe ServiceDown }
            }
        }
    }

    @Test
    fun shorten_hugeAnswer_readsOnlyTheStart() {
        outcomeOf(TINYURL, 200, "https://tinyurl.com/" + "a".repeat(2_000_000)) shouldBe ServiceDown
        outcomeOf(IS_GD, 200, """{"errorcode":1,"errormessage":"${"x".repeat(5_000)}"}""")
            .shouldBeInstanceOf<LinkRefused>()
            .message
            .shouldNotBeNull()
            .length shouldBeLessThan 201
    }

    @Test
    fun shorten_tooManyRequests_saysWhenToTryAgain() {
        val body = """{"error":"Too many requests","code":"rate_limit_exceeded","hint":"Sign in"}"""
        outcomeOf(SPOO_ME, 429, body, "Retry-After" to "42") shouldBe Busy(42)
        outcomeOf(SPOO_ME, 429, body) shouldBe Busy(null)
        outcomeOf(SPOO_ME, 429, "<html>", "Retry-After" to "Wed, 23 Dec 2026 14:01:30 GMT") shouldBe Busy(90)
        outcomeOf(TINYURL, 429, "") shouldBe Busy(null)
        outcomeOf(IS_GD, 502, """{"errorcode":3,"errormessage":"Slow down"}""", "Retry-After" to "60") shouldBe Busy(60)
    }

    @Test
    fun shorten_redirect_isNotFollowed() {
        for (code in listOf(301, 302, 307, 308)) {
            for (service in ShortenerId.entries) {
                outcomeOf(service, code, "", "Location" to "https://${service.host}/other") shouldBe ServiceDown
            }
        }
        services.server.requestCount shouldBe 4 * ShortenerId.entries.size
    }

    // When nothing comes back

    @Test
    fun shorten_noAnswerInTime_timesOutAndIsNotSentAgain() {
        services.server.enqueue(MockResponse.Builder().headersDelay(3, TimeUnit.SECONDS).build())

        shorten(IS_GD, with = services.shortener(partMillis = 200)) shouldBe Unreachable(timedOut = true)

        services.server.requestCount shouldBe 1
    }

    /** With a second address to try, OkHttp would send the request again, and there might be two short links. */
    @Test
    fun shorten_connectionLost_isNotSentAgain() {
        services.addresses = listOf(ServiceServer.here, ServiceServer.alsoHere)
        services.server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build())
        services.answer(201, SPOO_MADE)

        shorten(SPOO_ME) shouldBe Unreachable(timedOut = false)
    }

    @Test
    fun shorten_offline_isUnreachable() {
        services.addresses = emptyList()

        shorten(IS_GD) shouldBe Unreachable(timedOut = false)
    }

    /** A phone with broken IPv6: the first address doesn't answer, the second does. */
    @Test
    fun shorten_firstAddressDead_usesTheNext() {
        services.addresses = listOf(ServiceServer.nowhere, ServiceServer.here)

        outcomeOf(SPOO_ME, 201, SPOO_MADE) shouldBe Made("https://spoo.me/mylink")
    }

    /** Whoever answers isn't the service: nothing about the link was sent. */
    @Test
    fun shorten_certificateNotTrusted_sendsNothing() {
        services.answer(201, SPOO_MADE)

        shorten(SPOO_ME, with = services.shortener(trusted = false)) shouldBe ServiceDown

        services.server.requestCount shouldBe 0
    }

    /** A kept connection may have died unnoticed, and the next request on it isn't repeated. */
    @Test
    fun shorten_twice_usesANewConnectionEachTime() {
        repeat(2) {
            services.answer(201, SPOO_MADE)
            shorten(SPOO_ME) shouldBe Made("https://spoo.me/mylink")
        }

        val requests = List(2) { services.sent() }
        requests.map { it.connectionIndex }.distinct().size shouldBe 2
        // HTTP/2 now and then failed a request while its connection was being closed (ServiceHttpClient).
        requests.map { it.version }.distinct() shouldBe listOf("HTTP/1.1")
    }

    @Test
    fun shorten_cancelled_stopsWaiting() {
        services.server.enqueue(MockResponse.Builder().headersDelay(4, TimeUnit.SECONDS).build())
        runBlocking {
            withTimeout(2_000) {
                val job = launch(Dispatchers.IO) { services.shortener().shorten(IS_GD, LINK, null) }
                services.sent()
                job.cancel()
                job.join()
            }
        }
    }

    /** OkHttp itself sends a request again after "503, try again at once", which could make two short links. */
    @Test
    fun shorten_askedToRetryAtOnce_stillSendsOnce() {
        for (service in ShortenerId.entries) {
            val before = services.server.requestCount
            services.answer(503, "", "Retry-After" to "0")
            services.answer(503, "", "Retry-After" to "0")

            shorten(service) shouldBe ServiceDown

            services.server.requestCount - before shouldBe 1
            // Uses up the second answer.
            shorten(service)
        }
    }

    @Test
    fun shorten_deeplyNestedAnswers_areNoAnswer() {
        for (open in listOf("[", """{"a":""", """{"shorturl":[""", """[{"a":""")) {
            val body = open.repeat(65_000 / open.length)
            withClue(open) {
                outcomeOf(IS_GD, 200, body) shouldBe ServiceDown
                outcomeOf(SPOO_ME, 201, body) shouldBe ServiceDown
            }
        }
    }

    private companion object {
        const val LINK = "https://www.example.org/spring-recipes?id=7&lang=en#lemon"

        /** The documentation's example, 2026-12-23. */
        const val SPOO_MADE =
            """{"alias":"mylink","short_url":"https://spoo.me/mylink","long_url":"https://example.com/long",""" +
                """"owner_id":null,"created_at":1704067200,"status":"ACTIVE","private_stats":null}"""
    }
}
