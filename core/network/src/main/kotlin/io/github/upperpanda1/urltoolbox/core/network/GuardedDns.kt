package io.github.upperpanda1.urltoolbox.core.network

import io.github.upperpanda1.urltoolbox.core.url.net.AddressPolicy
import okhttp3.Dns
import java.net.InetAddress
import java.net.UnknownHostException

/** Thrown when a name resolves to an address the policy refuses; nothing is sent to it. */
class BlockedAddressException(
    host: String,
) : UnknownHostException("$host resolves to a refused address")

/**
 * Resolves names with [delegate], then refuses the whole answer if any address is refused by [policy].
 * OkHttp connects only to the addresses this returns, so a name that later re-resolves elsewhere (DNS
 * rebinding) can't slip through. IP-literal hosts never reach a `Dns` (M1b plan, fact F1): the tracer
 * checks those itself before each request.
 */
class GuardedDns(
    private val policy: AddressPolicy,
    private val delegate: Dns = Dns.SYSTEM,
) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = delegate.lookup(hostname)
        if (addresses.any { !policy.allows(it) }) throw BlockedAddressException(hostname)
        return addresses
    }
}
