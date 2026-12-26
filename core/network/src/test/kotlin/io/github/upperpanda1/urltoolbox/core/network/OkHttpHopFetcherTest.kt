package io.github.upperpanda1.urltoolbox.core.network

import io.github.upperpanda1.urltoolbox.core.url.net.AddressPolicy
import io.github.upperpanda1.urltoolbox.core.url.net.PublicAddressesOnly
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.HopResponse
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.RedirectTracer
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceEvent
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Dns
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class OkHttpHopFetcherTest {
    private val server = MockWebServer()
    private val allowAll = AddressPolicy { true }

    /** Every `*.test` name resolves to the mock server, so links look like real ones. */
    private val testDns =
        Dns { host ->
            if (host.endsWith(".test")) listOf(InetAddress.getLoopbackAddress()) else throw UnknownHostException(host)
        }

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun url(
        host: String = "a.test",
        path: String = "/",
    ) = "http://$host:${server.port}$path"

    private fun fetcher(
        policy: AddressPolicy = allowAll,
        dns: Dns = testDns,
        timeouts: TracerHttpClient.Timeouts = TracerHttpClient.Timeouts(),
    ) = OkHttpHopFetcher(TracerHttpClient.create(policy, dns, timeouts, Proxy.NO_PROXY))

    private fun response(
        code: Int,
        vararg headers: Pair<String, String>,
        body: String = "",
    ) = MockResponse
        .Builder()
        .code(code)
        .apply { headers.forEach { (name, value) -> addHeader(name, value) } }
        .body(body)
        .build()

    private fun fetch(
        target: String,
        f: OkHttpHopFetcher = fetcher(),
    ) = runBlocking { f.fetch(target) }

    @Test
    fun fetch_redirect_isOneHeadWithPrivacyHeaders() {
        server.enqueue(response(301, "Location" to "https://b.test/x"))

        val answer = fetch(url()).shouldBeInstanceOf<HopResponse.Answer>()

        answer.status shouldBe 301
        answer.location shouldBe "https://b.test/x"
        val request = server.takeRequest()
        request.method shouldBe "HEAD"
        request.headers["User-Agent"] shouldBe TracerHttpClient.USER_AGENT
        request.headers["Accept-Language"] shouldBe "en"
        request.headers["Cookie"].shouldBeNull()
        request.headers["Referer"].shouldBeNull()
        server.requestCount shouldBe 1
    }

    @Test
    fun fetch_redirectWithCookie_neverSendsItBack() {
        server.enqueue(response(302, "Location" to "/next", "Set-Cookie" to "id=1"))
        server.enqueue(response(200, "Content-Type" to "image/png"))
        val f = fetcher()

        fetch(url(), f)
        fetch(url(path = "/next"), f)

        server.takeRequest()
        server.takeRequest().headers["Cookie"].shouldBeNull()
    }

    @Test
    fun fetch_headRefused_retriesOnceWithRangedGet() {
        server.enqueue(response(405))
        server.enqueue(response(200, "Content-Type" to "text/html", body = "<p>hello</p>"))

        val answer = fetch(url()).shouldBeInstanceOf<HopResponse.Answer>()

        answer.status shouldBe 200
        answer.html shouldBe "<p>hello</p>"
        server.takeRequest().method shouldBe "HEAD"
        val get = server.takeRequest()
        get.method shouldBe "GET"
        get.headers["Range"] shouldBe "bytes=0-65535"
    }

    @Test
    fun fetch_htmlPage_readsTheBodyForAMetaRefresh() {
        val page = """<meta http-equiv="refresh" content="0;url=/next">"""
        server.enqueue(response(200, "Content-Type" to "text/html; charset=utf-8"))
        server.enqueue(response(200, "Content-Type" to "text/html; charset=utf-8", body = page))

        fetch(url()).shouldBeInstanceOf<HopResponse.Answer>().html shouldBe page
        server.requestCount shouldBe 2
    }

    @Test
    fun fetch_nonHtmlPage_needsOnlyTheHead() {
        server.enqueue(response(200, "Content-Type" to "application/pdf"))

        fetch(url()).shouldBeInstanceOf<HopResponse.Answer>().html.shouldBeNull()
        server.requestCount shouldBe 1
    }

    @Test
    fun fetch_refreshHeaderOnHead_needsNoBody() {
        server.enqueue(response(200, "Content-Type" to "text/html", "Refresh" to "0;url=/r"))

        fetch(url()).shouldBeInstanceOf<HopResponse.Answer>().refresh shouldBe "0;url=/r"
        server.requestCount shouldBe 1
    }

    @Test
    fun fetch_largePage_readsAtMost64Kb() {
        server.enqueue(response(200, "Content-Type" to "text/html"))
        server.enqueue(response(200, "Content-Type" to "text/html", body = "x".repeat(200_000)))

        fetch(url()).shouldBeInstanceOf<HopResponse.Answer>().html!!.length shouldBeLessThanOrEqual 65_536
    }

    @Test
    fun fetch_botCheck_isMarkedAsChallenge() {
        server.enqueue(response(403, "cf-mitigated" to "challenge"))
        server.enqueue(response(403, "cf-mitigated" to "challenge"))

        fetch(url()).shouldBeInstanceOf<HopResponse.Answer>().challenge shouldBe true
    }

    @Test
    fun fetch_slowServer_timesOut() {
        server.enqueue(MockResponse.Builder().headersDelay(2, TimeUnit.SECONDS).build())
        val quick = TracerHttpClient.Timeouts(connectMillis = 300, readMillis = 300, callMillis = 1_000)

        fetch(url(), fetcher(timeouts = quick)) shouldBe HopResponse.Failed(FailReason.TIMEOUT)
    }

    @Test
    fun fetch_nameResolvingToPrivateAddress_isBlockedAndNotContacted() {
        val toPrivate = Dns { listOf(InetAddress.getByName("10.0.0.1")) }

        fetch("http://intranet.example/", fetcher(policy = PublicAddressesOnly, dns = toPrivate)) shouldBe
            HopResponse.Blocked
        server.requestCount shouldBe 0
    }

    @Test
    fun fetch_unknownName_isNameNotFound() {
        fetch(url(host = "nowhere.invalid")) shouldBe HopResponse.Failed(FailReason.NAME_NOT_FOUND)
    }

    @Test
    fun fetch_untrustedCertificate_isTlsFailure() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("a.test").build()
        server.useHttps(
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
                .sslSocketFactory(),
        )
        server.enqueue(response(200))

        fetch("https://a.test:${server.port}/") shouldBe HopResponse.TlsFailure
    }

    /** A server that breaks off the handshake says nothing about its certificate. */
    @Test
    fun fetch_brokenHandshake_isNotABadCertificate() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("a.test").build()
        server.useHttps(
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
                .sslSocketFactory(),
        )
        server.enqueue(MockResponse.Builder().failHandshake().build())
        fetch("https://a.test:${server.port}/") shouldBe HopResponse.Failed(FailReason.OTHER)
    }

    @Test
    fun fetch_certificateForAnotherName_isTlsFailure() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("b.test").build()
        server.useHttps(
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
                .sslSocketFactory(),
        )
        server.enqueue(response(200))
        val trusting = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        val client =
            TracerHttpClient
                .create(allowAll, testDns, TracerHttpClient.Timeouts(), Proxy.NO_PROXY)
                .newBuilder()
                .sslSocketFactory(trusting.sslSocketFactory(), trusting.trustManager)
                .build()

        fetch("https://a.test:${server.port}/", OkHttpHopFetcher(client)) shouldBe HopResponse.TlsFailure
    }

    @Test
    fun fetch_cancelled_stopsPromptly() {
        server.enqueue(MockResponse.Builder().headersDelay(5, TimeUnit.SECONDS).build())
        val started = System.nanoTime()
        runBlocking {
            val job = launch { fetcher().fetch(url()) }
            delay(200)
            job.cancel()
            job.join()
        }
        ((System.nanoTime() - started) / 1_000_000 < 2_000) shouldBe true
    }

    @Test
    fun trace_realChain_followsRedirectAndMetaRefresh() {
        val page = """<html><head><meta http-equiv="refresh" content="0; url=${url(
            host = "c.test",
            path = "/end",
        )}"></head>"""
        server.enqueue(response(302, "Location" to url(host = "b.test", path = "/page")))
        server.enqueue(response(200, "Content-Type" to "text/html"))
        server.enqueue(response(200, "Content-Type" to "text/html", body = page))
        server.enqueue(response(200, "Content-Type" to "image/png"))

        val result =
            runBlocking {
                RedirectTracer(fetcher(), allowAll)
                    .trace(url())
                    .filterIsInstance<TraceEvent.Finished>()
                    .first()
                    .result
            }

        result.stop shouldBe TraceStop.Destination
        result.hops.map { it.url } shouldContainExactly
            listOf(url(), url(host = "b.test", path = "/page"), url(host = "c.test", path = "/end"))
        result.hops.map { it.leftBy } shouldContainExactly listOf(LeftBy.REDIRECT, LeftBy.PAGE_REDIRECT, null)
    }

    @Test
    fun guardedDns_mixedAnswer_isRefusedWhole() {
        val mixed = Dns { listOf(InetAddress.getByName("8.8.8.8"), InetAddress.getByName("192.168.0.2")) }
        val error = runCatching { GuardedDns(PublicAddressesOnly, mixed).lookup("example.com") }.exceptionOrNull()

        error.shouldBeInstanceOf<BlockedAddressException>().message!! shouldContain "example.com"
    }

    @Test
    fun guardedDns_publicAnswer_isPassedThrough() {
        val public = Dns { listOf(InetAddress.getByName("8.8.8.8")) }

        GuardedDns(PublicAddressesOnly, public).lookup("example.com") shouldBe listOf(InetAddress.getByName("8.8.8.8"))
    }

    /** Some servers only answer HEAD wrongly; the GET a browser would send decides. */
    @Test
    fun fetch_headAnsweredWithAnError_asksAgainWithGet() {
        for (code in listOf(400, 403, 404, 405, 500, 501, 503)) {
            server.enqueue(response(code))
            server.enqueue(response(301, "Location" to "https://b.example/"))

            (fetch(url()) as HopResponse.Answer).location shouldBe "https://b.example/"
            server.takeRequest().method shouldBe "HEAD"
            server.takeRequest().method shouldBe "GET"
        }
    }

    @Test
    fun fetch_rateLimited_isNotAskedAgain() {
        server.enqueue(response(429))

        (fetch(url()) as HopResponse.Answer).status shouldBe 429
        server.requestCount shouldBe 1
    }

    @Test
    fun fetch_rangeNotSatisfiable_keepsTheHeadAnswer() {
        server.enqueue(response(200, "Content-Type" to "text/html"))
        server.enqueue(response(416))

        (fetch(url()) as HopResponse.Answer).status shouldBe 200
    }

    /** A Refresh header without a link only reloads the page, so the page itself still has to be read. */
    @Test
    fun fetch_refreshHeaderWithoutALink_readsThePage() {
        server.enqueue(response(200, "Content-Type" to "text/html", "Refresh" to "300"))
        server.enqueue(response(200, "Content-Type" to "text/html", "Refresh" to "300", body = "<p>hello</p>"))

        (fetch(url()) as HopResponse.Answer).html shouldBe "<p>hello</p>"
    }

    /** Every request is a visit the sender may see, so OkHttp's own second try after a 503 is off as well. */
    @Test
    fun fetch_askedToRetryAtOnce_isNotSentAgain() {
        repeat(4) { server.enqueue(response(503, "Retry-After" to "0")) }

        fetch(url()).shouldBeInstanceOf<HopResponse.Answer>().status shouldBe 503

        // One HEAD, and the one GET that any refused HEAD gets.
        server.requestCount shouldBe 2
    }
}
