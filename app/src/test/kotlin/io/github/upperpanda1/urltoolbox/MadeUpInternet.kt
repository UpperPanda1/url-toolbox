package io.github.upperpanda1.urltoolbox

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.security.KeyStore
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * All of the internet as far as the app under test can tell: a proxy on this machine, set the way a phone's Wi-Fi
 * settings do it, and a certificate the system trusts. The app itself runs unchanged. Notes every server that is
 * asked for.
 *
 * Create it after the app has started: Android resets the proxy while starting it, and the app would then reach for
 * the real internet. [checkInPlace] makes sure that can't happen.
 */
class MadeUpInternet : AutoCloseable {
    /** The servers the app connected to, as `host:port`. */
    val contacted = CopyOnWriteArrayList<String>()
    private val bodies = CopyOnWriteArrayList<String>()
    private val keys = CopyOnWriteArrayList<String>()
    private val paths = CopyOnWriteArrayList<String>()
    private var answer = MockResponse(code = 500)

    private val certificate =
        HeldCertificate
            .Builder()
            .addSubjectAlternativeName("spoo.me")
            .addSubjectAlternativeName("api.t.ly")
            .addSubjectAlternativeName("www.virustotal.com")
            .addSubjectAlternativeName("rdap.verisign.com")
            .build()
    private val trustStore =
        File.createTempFile("trust", ".p12").apply {
            val store = KeyStore.getInstance("PKCS12")
            store.load(null, null)
            store.setCertificateEntry("made-up", certificate.certificate)
            outputStream().use { store.store(it, PASSWORD.toCharArray()) }
        }
    private val server =
        MockWebServer().apply {
            useHttps(
                HandshakeCertificates
                    .Builder()
                    .heldCertificate(certificate)
                    .build()
                    .sslSocketFactory(),
            )
            dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        paths += request.url.encodedPath
                        bodies += request.body?.utf8().orEmpty()
                        keys += (request.headers["Authorization"] ?: request.headers["x-apikey"]).orEmpty()
                        return answer
                    }
                }
            start()
        }
    private val proxy = NotingProxy(server.port) { contacted += it }
    private val before: Map<String, String?>

    init {
        val settings =
            mapOf(
                "http.proxyHost" to "127.0.0.1",
                "http.proxyPort" to "${proxy.port}",
                "http.nonProxyHosts" to "",
                "https.proxyHost" to "127.0.0.1",
                "https.proxyPort" to "${proxy.port}",
                "javax.net.ssl.trustStore" to trustStore.path,
                "javax.net.ssl.trustStoreType" to "PKCS12",
                "javax.net.ssl.trustStorePassword" to PASSWORD,
            )
        before = settings.keys.associateWith { System.getProperty(it) }
        settings.forEach { (name, value) -> System.setProperty(name, value) }
        checkInPlace()
    }

    /** Fails unless every request would come here. To be called before a tap that sends something. */
    fun checkInPlace() {
        for (site in listOf("https://spoo.me/", "http://example.org/")) {
            val proxies = ProxySelector.getDefault().select(URI(site))
            check(
                proxies.all { (it.address() as? InetSocketAddress)?.port == proxy.port },
            ) { "$site goes to $proxies" }
        }
    }

    fun answers(
        body: String,
        code: Int = 200,
    ) {
        answer = MockResponse(code = code, body = body)
    }

    fun lastBody(): String = bodies.lastOrNull().orEmpty()

    fun lastPath(): String = paths.lastOrNull().orEmpty()

    /** The last request's key, whichever header it came in. */
    fun lastKey(): String = keys.lastOrNull().orEmpty()

    override fun close() {
        before.forEach { (name, value) ->
            if (value == null) System.clearProperty(name) else System.setProperty(name, value)
        }
        proxy.close()
        server.close()
        trustStore.delete()
    }

    private companion object {
        const val PASSWORD = "made-up"
    }
}

/** An https proxy that notes which server is wanted, and connects to [target] on this machine whichever it is. */
private class NotingProxy(
    private val target: Int,
    private val note: (String) -> Unit,
) : AutoCloseable {
    private val listener = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
    val port: Int get() = listener.localPort

    init {
        thread(isDaemon = true) {
            // Ends when the listener is closed.
            while (true) serve(runCatching { listener.accept() }.getOrNull() ?: break)
        }
    }

    private fun serve(client: Socket) {
        thread(isDaemon = true) {
            // Read byte by byte: whatever follows the empty line belongs to the server.
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) {
                val next = client.getInputStream().read()
                if (next < 0) return@thread
                head.append(next.toChar())
            }
            note(head.split(' ')[1])
            val server = Socket(InetAddress.getLoopbackAddress(), target)
            client.getOutputStream().write("HTTP/1.1 200 OK\r\n\r\n".toByteArray())
            thread(isDaemon = true) { runCatching { client.getInputStream().copyTo(server.getOutputStream()) } }
            runCatching { server.getInputStream().copyTo(client.getOutputStream()) }
            client.close()
        }
    }

    override fun close() = listener.close()
}
