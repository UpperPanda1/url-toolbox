package io.github.upperpanda1.urltoolbox.core.network

import io.github.upperpanda1.urltoolbox.core.url.net.PublicAddressesOnly
import io.github.upperpanda1.urltoolbox.core.url.trace.HopResponse
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * A proxy the person set up by name (such as `localhost` for Orbot) is their choice, so the tracer's
 * private-address guard, which is for the links it follows, must not refuse it.
 */
class ResolvingProxySelectorTest {
    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun selectorOf(vararg proxies: Proxy) =
        object : ProxySelector() {
            override fun select(uri: URI): List<Proxy> = proxies.toList()

            override fun connectFailed(
                uri: URI,
                sa: SocketAddress,
                ioe: IOException,
            ) = Unit
        }

    @Test
    fun fetch_httpProxyGivenByName_isReachedThoughItIsOnLoopback() {
        server.enqueue(MockResponse.Builder().code(200).build())
        val named = Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved("localhost", server.port))
        val client = TracerHttpClient.create(PublicAddressesOnly, systemProxies = { selectorOf(named) })

        val answer = runBlocking { OkHttpHopFetcher(client).fetch("http://example.com/p") }

        answer.shouldBeInstanceOf<HopResponse.Answer>().status shouldBe 200
        server.takeRequest().target shouldBe "http://example.com/p"
    }

    @Test
    fun select_namedHttpProxy_isResolved() {
        val named = Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved("localhost", 8118))

        val chosen = ResolvingProxySelector { selectorOf(named) }.select(URI("http://example.com/")).single()

        val address = chosen.address() as InetSocketAddress
        address.isUnresolved shouldBe false
        address.port shouldBe 8118
        chosen.type() shouldBe Proxy.Type.HTTP
    }

    @Test
    fun select_socksOrResolvedProxy_isPassedOnAsIs() {
        val socks = Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved("localhost", 9050))
        val resolved = Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 8118))

        ResolvingProxySelector { selectorOf(socks, resolved, Proxy.NO_PROXY) }
            .select(URI("http://example.com/")) shouldContainExactly listOf(socks, resolved, Proxy.NO_PROXY)
    }

    @Test
    fun select_noSystemProxy_goesDirect() {
        ResolvingProxySelector { null }.select(URI("http://example.com/")) shouldContainExactly
            listOf(Proxy.NO_PROXY)
        ResolvingProxySelector { selectorOf() }.select(URI("http://example.com/")) shouldContainExactly
            listOf(Proxy.NO_PROXY)
    }
}
