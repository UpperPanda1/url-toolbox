package io.github.upperpanda1.urltoolbox.core.url.net

import io.github.upperpanda1.urltoolbox.core.url.analyze.HostIp
import io.github.upperpanda1.urltoolbox.core.url.analyze.isPrivate
import io.github.upperpanda1.urltoolbox.core.url.analyze.parseHostIp
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/** Decides which resolved addresses the redirect tracer may connect to (url-safety-engine.md §4). */
fun interface AddressPolicy {
    fun allows(address: InetAddress): Boolean
}

/**
 * The production policy: public addresses only. Refuses everything the offline check calls private
 * (loopback, private ranges, CGNAT, link-local, multicast, broadcast, IPv4 carried in IPv6), which
 * also keeps the tracer clear of Android 17's local-network rule (03-requirements.md AN-7).
 */
object PublicAddressesOnly : AddressPolicy {
    override fun allows(address: InetAddress): Boolean = !address.toHostIp().isPrivate()
}

/**
 * True when [host] is an IP address in any form a browser accepts (`0x7f.1`, `2130706433`, `[::1]`)
 * and [policy] refuses it. OkHttp connects to IP-literal hosts without asking its DNS, so these must be
 * checked before the request (M1b plan, fact F1). Names return false; they are checked after DNS.
 */
fun hostIsBlockedLiteral(
    host: String,
    policy: AddressPolicy,
): Boolean {
    val ip = parseHostIp(host) ?: return false
    return !policy.allows(ip.toInetAddress())
}

private fun InetAddress.toHostIp(): HostIp =
    when (this) {
        is Inet6Address -> HostIp.V6(this)
        is Inet4Address ->
            HostIp.V4(
                address.fold(0L) { acc, b -> (acc shl Byte.SIZE_BITS) or (b.toLong() and BYTE_MASK) },
            )
        else -> error("unknown address type")
    }

private fun HostIp.toInetAddress(): InetAddress =
    when (this) {
        is HostIp.V6 -> address
        is HostIp.V4 ->
            InetAddress.getByAddress(
                ByteArray(IPV4_BYTES) { i -> (value shr ((IPV4_BYTES - 1 - i) * Byte.SIZE_BITS)).toByte() },
            )
    }

private const val BYTE_MASK = 0xFFL
private const val IPV4_BYTES = 4
