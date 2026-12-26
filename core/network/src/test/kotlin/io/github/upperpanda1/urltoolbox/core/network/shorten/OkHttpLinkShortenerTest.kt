package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.Busy
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.EndingUnavailable
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.KeyRefused
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.LinkRefused
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.Made
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.ServiceDown
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome.Unreachable
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.IS_GD
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.SPOO_ME
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.TINYURL
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.T_LY
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId.V_GD
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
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
        key: ApiKey? = KEY.takeIf { service.needsKey },
    ): ShortenOutcome = runBlocking { with.shorten(service, link, ending, key) }

    private fun outcomeOf(
        service: ShortenerId,
        code: Int,
        body: String,
        vararg headers: Pair<String, String>,
        key: ApiKey? = KEY.takeIf { service.needsKey },
    ): ShortenOutcome {
        services.answer(code, body, *headers)
        return shorten(service, key = key).also { services.sent() }
    }

    private fun request(
        service: ShortenerId,
        link: String = LINK,
        ending: String? = null,
        key: ApiKey? = KEY.takeIf { service.needsKey },
    ): RecordedRequest {
        services.answer(500, "")
        shorten(service, link, ending, key = key)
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
        for (service in ASKED) {
            withClue(service) {
                val headers = request(service).headers
                headers["User-Agent"] shouldBe "URL Toolbox (Android)"
                headers["Cookie"].shouldBeNull()
                headers["Referer"].shouldBeNull()
                headers["Origin"].shouldBeNull()
                headers["Authorization"] shouldBe "Bearer ${KEY.secret}".takeIf { service.needsKey }
            }
        }
        services.contacted.distinct() shouldContainExactly
            listOf("spoo.me", "is.gd", "v.gd", "tinyurl.com", "api.t.ly")
    }

    // With a key

    @Test
    fun shorten_tly_postsJsonWithTheKey() {
        val request = request(T_LY, ending = "lemon")

        request.method shouldBe "POST"
        request.url.toString() shouldBe "https://api.t.ly/api/v1/link/shorten"
        request.headers["Authorization"] shouldBe "Bearer made-up-key"
        request.headers["Accept"] shouldBe "application/json"
        // Its rule for endings isn't known, so none is sent.
        request.json() shouldBe mapOf("long_url" to LINK, "domain" to "https://t.ly/")
    }

    @Test
    fun shorten_tinyUrlWithAKey_usesTheirOwnInterface() {
        val request = request(TINYURL, ending = "lemon", key = KEY)

        request.method shouldBe "POST"
        request.url.toString() shouldBe "https://api.tinyurl.com/create"
        request.headers["Authorization"] shouldBe "Bearer made-up-key"
        request.json() shouldBe mapOf("url" to LINK, "alias" to "lemon")
        request(TINYURL, key = KEY).json() shouldNotContainKey "alias"
    }

    @Test
    fun shorten_spooMeWithAKey_isTheSameRequestWithTheKey() {
        val request = request(SPOO_ME, ending = "lemon-tart", key = KEY)

        request.url.toString() shouldBe "https://spoo.me/api/v1/shorten"
        request.headers["Authorization"] shouldBe "Bearer made-up-key"
        request.json() shouldBe mapOf("long_url" to LINK, "alias" to "lemon-tart")
    }

    @Test
    fun shorten_serviceWithoutKeys_neverGetsOne() {
        for (service in listOf(IS_GD, V_GD)) request(service, key = KEY).headers["Authorization"].shouldBeNull()
    }

    @Test
    fun shorten_tlyWithoutAKey_asksNobody() {
        shorten(T_LY, key = null) shouldBe KeyRefused

        services.contacted.shouldBeEmpty()
    }

    @Test
    fun shorten_serviceThatIsUsedOnItsWebsite_asksNobody() {
        shorten(ShortenerId.SMARTLNKS, key = KEY)

        services.contacted.shouldBeEmpty()
    }

    /** A redirect would take the key to whoever it names. */
    @Test
    fun shorten_redirectWithAKey_isNotFollowed() {
        for (service in ASKED.filter { it.keyOwner != null }) {
            for (code in listOf(301, 302, 307, 308)) {
                outcomeOf(service, code, "", "Location" to "https://${service.host}/other", key = KEY) shouldBe
                    ServiceDown
            }
        }
        services.server.requestCount shouldBe 3 * 4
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

    @Test
    fun shorten_tly_everyDocumentedAnswer() {
        outcomeOf(
            T_LY,
            200,
            """{"short_url":"https://t.ly/OYXL","short_id":"OYXL","domain":"https://t.ly/"}""",
        ) shouldBe
            Made("https://t.ly/OYXL")
        for (code in listOf(401, 402, 403)) {
            outcomeOf(T_LY, code, """{"message":"Unauthenticated."}""") shouldBe KeyRefused
        }
        outcomeOf(T_LY, 401, "<html>") shouldBe KeyRefused
        // A wall in front of the site, as t.ly's pages have one, says nothing about the key.
        outcomeOf(T_LY, 403, "<html>") shouldBe ServiceDown
        outcomeOf(T_LY, 422, """{"message":"The long url is invalid.","errors":{"long_url":["Invalid"]}}""") shouldBe
            LinkRefused("The long url is invalid.")
        outcomeOf(T_LY, 400, "<html>") shouldBe LinkRefused(null)
        outcomeOf(T_LY, 429, """{"message":"Too Many Attempts."}""", "Retry-After" to "30") shouldBe Busy(30)
        outcomeOf(T_LY, 500, """{"message":"Server Error"}""") shouldBe ServiceDown
        // A link on the account's own domain was asked not to be made.
        outcomeOf(T_LY, 200, """{"short_url":"https://go.example/OYXL"}""") shouldBe ServiceDown
    }

    @Test
    fun shorten_tinyUrlWithAKey_everyDocumentedAnswer() {
        fun tiny(
            code: Int,
            body: String,
            vararg headers: Pair<String, String>,
        ) = outcomeOf(TINYURL, code, body, *headers, key = KEY)
        tiny(200, TINY_MADE) shouldBe Made("https://tinyurl.com/lemon")
        tiny(401, """{"code":1,"data":[],"errors":["Unauthenticated."]}""") shouldBe KeyRefused
        tiny(405, """{"code":4,"data":[],"errors":["Permission denied"]}""") shouldBe KeyRefused
        tiny(401, "<html>") shouldBe KeyRefused
        tiny(403, "<html>") shouldBe ServiceDown
        tiny(200, """{"code":3,"data":[],"errors":["Forbidden"]}""") shouldBe KeyRefused
        tiny(422, """{"code":5,"data":[],"errors":["Alias is not available."]}""") shouldBe EndingUnavailable
        tiny(422, """{"code":5,"data":[],"errors":["Invalid URL"]}""") shouldBe LinkRefused("Invalid URL")
        tiny(422, """{"code":5,"data":[],"errors":[]}""") shouldBe LinkRefused(null)
        tiny(422, "<html>") shouldBe LinkRefused(null)
        tiny(500, """{"code":7,"data":[],"errors":["Internal error"]}""") shouldBe ServiceDown
        tiny(429, "", "Retry-After" to "7") shouldBe Busy(7)
        // The keyless address answers with the bare link; this one doesn't.
        tiny(200, "https://tinyurl.com/lemon") shouldBe ServiceDown
    }

    @Test
    fun shorten_spooMeWithAKey_saysWhenTheKeyIsTheProblem() {
        fun spoo(
            code: Int,
            body: String,
        ) = outcomeOf(SPOO_ME, code, body, key = KEY)
        spoo(201, SPOO_MADE) shouldBe Made("https://spoo.me/mylink")
        spoo(401, """{"error":"Invalid or expired API key","code":"unauthorized"}""") shouldBe KeyRefused
        spoo(401, "<html>") shouldBe KeyRefused
        spoo(403, "<html>") shouldBe ServiceDown
        spoo(403, """{"error":"API key missing required scope","code":"forbidden"}""") shouldBe KeyRefused
        spoo(403, """{"error":"Blocked URL","code":"forbidden","field":"long_url"}""") shouldBe
            LinkRefused("Blocked URL")
        spoo(409, """{"error":"Alias already exists","code":"conflict"}""") shouldBe EndingUnavailable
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
                """{"code":0,"data":{"tiny_url":"https://tinyurl.com.evil.example/a"},"errors":[]}""",
                """{"code":0,"data":["https://tinyurl.com/a"],"errors":[]}""",
                """{"short_url":"https://t.ly.evil.example/a"}""",
                """{"short_url":"https://t.ly/"}""",
                "https://evil.example/abc",
                "https://tinyurl.com/",
                "https://tinyurl.com/abc https://evil.example",
            )
        for (service in ASKED) {
            for (answer in answers) {
                withClue("${service.host}: ${answer.take(60)}") {
                    outcomeOf(service, 200, answer) shouldBe ServiceDown
                    outcomeOf(service, 200, answer, key = KEY) shouldBe ServiceDown
                }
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
            for (service in ASKED) {
                outcomeOf(service, code, "", "Location" to "https://${service.host}/other") shouldBe ServiceDown
            }
        }
        services.server.requestCount shouldBe 4 * ASKED.size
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
                val job = launch(Dispatchers.IO) { services.shortener().shorten(IS_GD, LINK, null, null) }
                services.sent()
                job.cancel()
                job.join()
            }
        }
    }

    /** OkHttp itself sends a request again after "503, try again at once", which could make two short links. */
    @Test
    fun shorten_askedToRetryAtOnce_stillSendsOnce() {
        for (service in ASKED) {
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
        /** SmartLnks has nothing to ask. */
        val ASKED = ShortenerId.entries.filterNot { it.handOff }
        val KEY = ApiKey.of("made-up-key")!!

        /** The specification's example, shortened, 2026-12-26. */
        const val TINY_MADE =
            """{"data":{"domain":"tinyurl.com","alias":"lemon","deleted":false,"archived":false,"tags":[],""" +
                """"tiny_url":"https://tinyurl.com/lemon","url":"https://example.org/"},"code":0,"errors":[]}"""
        const val LINK = "https://www.example.org/spring-recipes?id=7&lang=en#lemon"

        /** The documentation's example, 2026-12-23. */
        const val SPOO_MADE =
            """{"alias":"mylink","short_url":"https://spoo.me/mylink","long_url":"https://example.com/long",""" +
                """"owner_id":null,"created_at":1704067200,"status":"ACTIVE","private_stats":null}"""
    }
}
