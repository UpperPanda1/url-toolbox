package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.rules.ExternalResource
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketAddress
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

/**
 * Stands in for every service at its real address: `https://spoo.me/…` and the others reach this server, over TLS and
 * on their own port, so the tests see the very requests the app would make. Nothing leaves the machine.
 */
class ServiceServer : ExternalResource() {
    val server = MockWebServer()

    /** Every name that was looked up: the hosts the app wanted to contact. */
    val contacted = CopyOnWriteArrayList<String>()

    /** What a name resolves to; [here] and [alsoHere] answer, [nowhere] doesn't. */
    var addresses = listOf(here)

    private val certificate =
        HeldCertificate
            .Builder()
            .apply {
                (ShortenerId.entries.map { it.host } + OTHERS).forEach { addSubjectAlternativeName(it) }
            }.build()

    override fun before() {
        server.useHttps(
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
                .sslSocketFactory(),
        )
        server.start()
    }

    override fun after() = server.close()

    fun shortener(
        partMillis: Long = 5_000,
        callMillis: Long = 5_000,
        trusted: Boolean = true,
    ) = OkHttpLinkShortener(client(partMillis, callMillis, trusted), Clock.fixed(NOW, ZoneOffset.UTC))

    /** The app's own client, except for where it finds the services and whom it trusts. */
    fun client(
        partMillis: Long = 5_000,
        callMillis: Long = 5_000,
        trusted: Boolean = true,
    ): OkHttpClient {
        val trust =
            HandshakeCertificates
                .Builder()
                .apply {
                    if (trusted) {
                        addTrustedCertificate(
                            certificate.certificate,
                        )
                    } else {
                        addPlatformTrustedCertificates()
                    }
                }.build()
        return ServiceHttpClient
            .create(partMillis, callMillis)
            .newBuilder()
            .proxy(Proxy.NO_PROXY)
            .dns(
                Dns {
                    contacted += it
                    addresses
                },
            ).socketFactory(ToServer())
            .sslSocketFactory(trust.sslSocketFactory(), trust.trustManager)
            .build()
    }

    /** The next request that arrived; fails at once instead of waiting for one that was never sent. */
    fun sent(): RecordedRequest = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS)) { "No request was sent" }

    fun answer(
        code: Int,
        body: String,
        vararg headers: Pair<String, String>,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .apply { headers.forEach { (name, value) -> addHeader(name, value) } }
            .body(body)
            .build(),
    )

    /** Sends connections to port 443 of [here] to the mock server's own port. */
    private inner class ToServer : SocketFactory() {
        override fun createSocket(): Socket =
            object : Socket() {
                override fun connect(
                    endpoint: SocketAddress,
                    timeout: Int,
                ) {
                    val wanted = endpoint as InetSocketAddress
                    check(wanted.port == HTTPS) { "Only https may be used, not port ${wanted.port}" }
                    val port = if (wanted.address == nowhere) CLOSED_PORT else server.port
                    super.connect(InetSocketAddress(here, port), timeout)
                }
            }

        override fun createSocket(
            host: String,
            port: Int,
        ) = error("unused")

        override fun createSocket(
            host: String,
            port: Int,
            localHost: InetAddress,
            localPort: Int,
        ) = error("unused")

        override fun createSocket(
            host: InetAddress,
            port: Int,
        ) = error("unused")

        override fun createSocket(
            address: InetAddress,
            port: Int,
            localAddress: InetAddress,
            localPort: Int,
        ) = error("unused")
    }

    companion object {
        val NOW: Instant = Instant.parse("2026-12-23T14:00:00Z")
        val here: InetAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        val alsoHere: InetAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 3))
        val nowhere: InetAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 2))
        private val OTHERS =
            listOf("api.tinyurl.com", "api.t.ly", "www.virustotal.com", "rdap.verisign.com", "rdap.nominet.uk")
        private const val HTTPS = 443
        private const val CLOSED_PORT = 1
    }
}
