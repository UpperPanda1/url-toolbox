package io.github.upperpanda1.urltoolbox.core.network

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * The system's proxies, with an HTTP proxy given by name resolved here (M1b review, finding 4).
 *
 * OkHttp looks up an unresolved HTTP proxy's name through the client's DNS, which for the tracer is
 * [GuardedDns]: a proxy on `localhost` (Orbot's HTTP port) would then be refused as a private address.
 * The proxy is the person's own setting, not a link being followed, so its name is resolved with the
 * system resolver instead. SOCKS proxies are left alone: Java connects to them itself.
 *
 * @param system the selector to ask on every request, so a proxy changed in the system settings counts.
 */
internal class ResolvingProxySelector(
    private val system: () -> ProxySelector?,
) : ProxySelector() {
    override fun select(uri: URI): List<Proxy> =
        system()
            ?.select(uri)
            .orEmpty()
            .map { it.resolved() }
            .ifEmpty { listOf(Proxy.NO_PROXY) }

    override fun connectFailed(
        uri: URI,
        sa: SocketAddress,
        ioe: IOException,
    ) {
        system()?.connectFailed(uri, sa, ioe)
    }

    private fun Proxy.resolved(): Proxy {
        val address = address() as? InetSocketAddress
        return if (type() == Proxy.Type.HTTP && address != null && address.isUnresolved) {
            // The constructor resolves the name; if that fails, OkHttp reports the proxy as unreachable.
            Proxy(type(), InetSocketAddress(address.hostString, address.port))
        } else {
            this
        }
    }
}
