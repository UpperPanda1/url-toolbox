package io.github.upperpanda1.urltoolbox.core.url.trace

import io.github.upperpanda1.urltoolbox.core.url.net.AddressPolicy
import io.github.upperpanda1.urltoolbox.core.url.net.PublicAddressesOnly
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/** One test per row of the hop-outcome table in url-safety-engine.md §4. */
class RedirectTracerTest {
    private class FakeFetcher(
        private val answers: Map<String, HopResponse>,
    ) : HopFetcher {
        val fetched = mutableListOf<String>()

        override suspend fun fetch(url: String): HopResponse {
            fetched += url
            return answers[url] ?: HopResponse.Answer(200, null, null, null)
        }
    }

    private fun redirect(
        to: String,
        status: Int = 301,
    ) = HopResponse.Answer(status, to, null, null)

    private fun trace(
        start: String,
        answers: Map<String, HopResponse>,
        policy: AddressPolicy = PublicAddressesOnly,
        maxHops: Int = 10,
    ): Pair<TraceResult, FakeFetcher> {
        val fetcher = FakeFetcher(answers)
        val result =
            runBlocking {
                RedirectTracer(
                    fetcher,
                    policy,
                    maxHops,
                ).trace(start).filterIsInstance<TraceEvent.Finished>().first().result
            }
        return result to fetcher
    }

    @Test
    fun trace_everyRedirectStatus_isFollowed() {
        for (status in listOf(301, 302, 303, 307, 308)) {
            val (result, _) =
                trace(
                    "https://a.example/",
                    mapOf(
                        "https://a.example/" to redirect("https://b.example/", status),
                    ),
                )
            result.hops.map { it.url } shouldContainExactly listOf("https://a.example/", "https://b.example/")
            result.stop shouldBe TraceStop.Destination
        }
    }

    @Test
    fun trace_notARedirectStatus_isTheDestination() {
        for (status in listOf(300, 304)) {
            val (result, _) =
                trace(
                    "https://a.example/",
                    mapOf(
                        "https://a.example/" to redirect("https://b.example/", status),
                    ),
                )
            result.hops.size shouldBe 1
            result.stop shouldBe TraceStop.Destination
        }
    }

    @Test
    fun trace_relativeAndProtocolRelativeLocation_resolvedAgainstTheHop() {
        val (result, _) =
            trace(
                "https://a.example/x/y",
                mapOf(
                    "https://a.example/x/y" to redirect("z"),
                    "https://a.example/x/z" to redirect("//b.example/w"),
                ),
            )
        result.hops.map { it.url } shouldContainExactly
            listOf("https://a.example/x/y", "https://a.example/x/z", "https://b.example/w")
    }

    @Test
    fun trace_locationWithoutFragment_keepsTheOriginalFragment() {
        val (result, _) =
            trace(
                "https://a.example/#part",
                mapOf("https://a.example/" to redirect("https://b.example/")),
            )
        result.hops.last().url shouldBe "https://b.example/#part"
    }

    @Test
    fun trace_fragmentIsNotSentToTheServer() {
        val (_, fetcher) = trace("https://a.example/p#frag", emptyMap())
        fetcher.fetched shouldContainExactly listOf("https://a.example/p")
    }

    @Test
    fun trace_redirectWithoutLocation_isBroken() {
        val (result, _) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to HopResponse.Answer(302, null, null, null),
                ),
            )
        result.stop shouldBe TraceStop.BrokenRedirect
    }

    @Test
    fun trace_redirectToUnparsableLocation_isBroken() {
        val (result, _) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to redirect("https://exa mple.com:99999/"),
                ),
            )
        result.stop shouldBe TraceStop.BrokenRedirect
    }

    @Test
    fun trace_redirectToOtherScheme_stopsWithoutFollowing() {
        val (result, fetcher) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to redirect("intent://x#Intent;end"),
                ),
            )
        result.stop shouldBe TraceStop.NonWebTarget("intent://x#Intent;end")
        fetcher.fetched.size shouldBe 1
    }

    @Test
    fun trace_refreshHeader_isAPageRedirect() {
        val (result, _) =
            trace(
                "https://a.example/",
                mapOf("https://a.example/" to HopResponse.Answer(200, null, "0;url=/next", null)),
            )
        result.hops.map { it.url } shouldContainExactly listOf("https://a.example/", "https://a.example/next")
        result.hops.first().leftBy shouldBe LeftBy.PAGE_REDIRECT
    }

    @Test
    fun trace_metaRefresh_isAPageRedirect() {
        val html = """<meta http-equiv="refresh" content="0; url=https://b.example/">"""
        val (result, _) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to HopResponse.Answer(200, null, null, html),
                ),
            )
        result.hops.last().url shouldBe "https://b.example/"
        result.hops.first().leftBy shouldBe LeftBy.PAGE_REDIRECT
    }

    @Test
    fun trace_clientOrServerError_isTheDestinationWithItsCode() {
        for (status in listOf(404, 410, 500, 502)) {
            val (result, _) =
                trace(
                    "https://a.example/",
                    mapOf(
                        "https://a.example/" to HopResponse.Answer(status, null, null, null),
                    ),
                )
            result.stop shouldBe TraceStop.ServerAnswered(status)
        }
    }

    @Test
    fun trace_refreshOnAnErrorPage_isNotFollowed() {
        val (result, _) =
            trace(
                "https://a.example/",
                mapOf("https://a.example/" to HopResponse.Answer(404, null, "0;url=/next", null)),
            )
        result.stop shouldBe TraceStop.ServerAnswered(404)
        result.hops.size shouldBe 1
    }

    @Test
    fun trace_rateLimitOrBotCheck_stopsEarly() {
        val (limited, _) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to HopResponse.Answer(429, null, null, null),
                ),
            )
        limited.stop shouldBe TraceStop.StoppedBySite
        val challenge = HopResponse.Answer(403, null, null, null, challenge = true)
        val (checked, _) = trace("https://a.example/", mapOf("https://a.example/" to challenge))
        checked.stop shouldBe TraceStop.StoppedBySite
    }

    @Test
    fun trace_tlsFailure_stops() {
        val (result, _) = trace("https://a.example/", mapOf("https://a.example/" to HopResponse.TlsFailure))
        result.stop shouldBe TraceStop.TlsProblem
    }

    @Test
    fun trace_networkFailures_stopWithTheReason() {
        for (reason in FailReason.entries) {
            val (result, _) = trace("https://a.example/", mapOf("https://a.example/" to HopResponse.Failed(reason)))
            result.stop shouldBe TraceStop.Failed(reason)
        }
    }

    @Test
    fun trace_nameResolvingToPrivateAddress_stops() {
        val (result, _) = trace("https://a.example/", mapOf("https://a.example/" to HopResponse.Blocked))
        result.stop shouldBe TraceStop.PrivateAddress("a.example")
    }

    @Test
    fun trace_privateLiteralLaterInTheChain_isNeverFetched() {
        val (result, fetcher) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to redirect("https://b.example/"),
                    "https://b.example/" to redirect("http://192.168.1.1/admin"),
                ),
            )
        result.stop shouldBe TraceStop.PrivateAddress("192.168.1.1")
        fetcher.fetched shouldContainExactly listOf("https://a.example/", "https://b.example/")
    }

    @Test
    fun trace_privateLiteralStart_isNeverFetched() {
        val (result, fetcher) = trace("http://0x7f.1/", emptyMap())
        result.stop.shouldBeInstanceOf<TraceStop.PrivateAddress>()
        fetcher.fetched.size shouldBe 0
    }

    @Test
    fun trace_hopCap_stopsAfterMaxHopsFetches() {
        val chain = (0 until 15).associate { i -> "https://h$i.example/" to redirect("https://h${i + 1}.example/") }
        val (result, fetcher) = trace("https://h0.example/", chain, maxHops = 10)
        result.stop shouldBe TraceStop.TooManyRedirects
        fetcher.fetched.size shouldBe 10
    }

    @Test
    fun trace_exactlyMaxHops_reachesTheDestination() {
        val chain = (0 until 9).associate { i -> "https://h$i.example/" to redirect("https://h${i + 1}.example/") }
        val (result, fetcher) = trace("https://h0.example/", chain, maxHops = 10)
        result.stop shouldBe TraceStop.Destination
        fetcher.fetched.size shouldBe 10
    }

    @Test
    fun trace_loop_isDetected() {
        val (result, fetcher) =
            trace(
                "https://a.example/",
                mapOf(
                    "https://a.example/" to redirect("https://b.example/"),
                    "https://b.example/" to redirect("https://a.example/"),
                ),
            )
        result.stop shouldBe TraceStop.Loop
        fetcher.fetched.size shouldBe 2
    }

    @Test
    fun trace_nonWebStart_isRefused() {
        val (result, fetcher) = trace("javascript:alert(1)", emptyMap())
        result.stop shouldBe TraceStop.NonWebTarget("javascript:alert(1)")
        fetcher.fetched.size shouldBe 0
    }

    @Test
    fun trace_emitsHostBeforeEachFetch() {
        val fetcher = FakeFetcher(mapOf("https://a.example/" to redirect("https://b.example/")))
        val events = runBlocking { RedirectTracer(fetcher, PublicAddressesOnly).trace("https://a.example/").toList() }
        events.filterIsInstance<TraceEvent.HopStarted>().map { it.host } shouldContainExactly
            listOf("a.example", "b.example")
        events.last().shouldBeInstanceOf<TraceEvent.Finished>()
    }

    @Test
    fun trace_cancelledCollector_stopsFetching() {
        val chain = (0 until 15).associate { i -> "https://h$i.example/" to redirect("https://h${i + 1}.example/") }
        val fetcher = FakeFetcher(chain)
        runBlocking { RedirectTracer(fetcher, PublicAddressesOnly).trace("https://h0.example/").take(3).toList() }
        // HopStarted, HopDone, HopStarted: the second fetch never starts once the collector has what it took.
        fetcher.fetched.size shouldBe 1
    }

    @Test
    fun trace_slowerThanTheBudget_stopsWithATimeoutAndKeepsFinishedHops() =
        runTest {
            // Each hop takes 15 s (under OkHttp's per-call limit); two of them exceed the 20 s budget.
            val slow =
                object : HopFetcher {
                    override suspend fun fetch(url: String): HopResponse {
                        delay(15.seconds)
                        return redirect(url + "x")
                    }
                }

            val result =
                RedirectTracer(slow, PublicAddressesOnly)
                    .trace("https://a.example/")
                    .filterIsInstance<TraceEvent.Finished>()
                    .first()
                    .result

            result.stop shouldBe TraceStop.Failed(FailReason.TIMEOUT)
            result.hops.map { it.url } shouldContainExactly listOf("https://a.example/")
            currentTime shouldBe 20_000L
        }

    @Test
    fun trace_withinTheBudget_isNotCut() =
        runTest {
            val quick =
                object : HopFetcher {
                    override suspend fun fetch(url: String): HopResponse {
                        delay(6.seconds) // three hops: 18 s, inside the 20 s budget
                        return if (url.endsWith(
                                "xx",
                            )
                        ) {
                            HopResponse.Answer(200, null, null, null)
                        } else {
                            redirect(url + "x")
                        }
                    }
                }

            val result =
                RedirectTracer(quick, PublicAddressesOnly)
                    .trace("https://a.example/")
                    .filterIsInstance<TraceEvent.Finished>()
                    .first()
                    .result

            result.stop shouldBe TraceStop.Destination
            result.hops.size shouldBe 3
        }

    @Test
    fun trace_blankLocation_isABrokenRedirect() {
        // An empty Location resolves to the same page; it is a broken redirect, not a loop.
        val (result, _) = trace("https://a.example/", mapOf("https://a.example/" to redirect("  ")))

        result.stop shouldBe TraceStop.BrokenRedirect
    }

    private fun page(html: String) = HopResponse.Answer(200, null, null, html)

    @Test
    fun trace_siteThatRedirectsToItself_needsCookies() {
        val start = "https://www.a.example/"
        trace(start, mapOf(start to redirect(start))).first.stop shouldBe TraceStop.NeedsCookies

        val (result, _) =
            trace(
                start,
                mapOf(
                    start to redirect("https://login.a.example/check"),
                    "https://login.a.example/check" to redirect(start),
                ),
            )
        result.stop shouldBe TraceStop.NeedsCookies
        result.hops.size shouldBe 2
    }

    @Test
    fun trace_pageThatReloadsItself_isTheDestination() {
        val start = "https://news.example/"
        val reload = "<meta http-equiv=refresh content='300;url=https://news.example/'><p>Today</p>"
        trace(start, mapOf(start to page(reload))).first.stop shouldBe TraceStop.Destination
        val header = HopResponse.Answer(200, null, refresh = "60; url=/", html = null)
        trace(start, mapOf(start to header)).first.stop shouldBe TraceStop.Destination
    }

    /** A header that only says "reload in a while" doesn't stop a browser from following the page. */
    @Test
    fun trace_headerThatReloads_andAPageThatLeadsOn() {
        val start = "https://a.example/"
        val html = "<meta http-equiv=refresh content='0;url=https://b.example/'>"
        val pages =
            mapOf(
                start to HopResponse.Answer(200, null, refresh = "30", html = html),
                "https://b.example/" to page("<p>Hi</p>"),
            )
        trace(start, pages).first.hops.map { it.url } shouldBe listOf(start, "https://b.example/")
    }

    @Test
    fun trace_locationWithATabInIt_isReadAsABrowserDoes() {
        val start = "https://a.example/"
        val pages = mapOf(start to redirect("ht\ttps://b.example/"), "https://b.example/" to page("<p>Hi</p>"))
        trace(start, pages).first.hops.map { it.url } shouldBe listOf(start, "https://b.example/")
    }

    @Test
    fun trace_scriptOnlyPage_isNotADestination() {
        val start = "https://short.example/a"
        val html = "<html><script>location.href='https://b.example/'</script></html>"
        trace(start, mapOf(start to page(html))).first.stop shouldBe TraceStop.ScriptRedirect
    }

    @Test
    fun trace_scriptPagePaddedPastTheReadLimit_saysMoreMayBeHidden() {
        val start = "https://short.example/a"
        val html = "<script>location.href='https://b.example/'</script><!--" + "x".repeat(65_536)
        trace(start, mapOf(start to page(html))).first.mayHideMore shouldBe true
    }
}
