package io.github.upperpanda1.urltoolbox.core.url.analyze

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

private const val IPV4_PARTS = 4
private const val BYTE_MASK = 0xFFL
private const val HEX_RADIX = 16
private const val OCTAL_RADIX = 8
private const val IPV4_BITS = 32
private const val BYTE_VALUES = BYTE_MASK + 1
private const val HEX_DIGITS = "0123456789abcdefABCDEF"

/** An IP address written in a host, in the form a browser would read it. */
internal sealed interface HostIp {
    data class V4(
        val value: Long,
    ) : HostIp {
        override fun toString(): String =
            (IPV4_PARTS - 1 downTo 0).joinToString(".") { shift ->
                ((value shr (shift * Byte.SIZE_BITS)) and BYTE_MASK).toString()
            }
    }

    data class V6(
        val address: Inet6Address,
    ) : HostIp {
        override fun toString(): String = address.hostAddress
    }
}

/**
 * Reads [host] as an IP address the way the WHATWG URL standard (and so a browser) does: IPv6 in
 * brackets, and IPv4 in decimal, hex (`0x7f`), octal (`017`) or with fewer than four parts
 * (`127.1`, `2130706433`). Returns null for ordinary names. Never does a DNS lookup.
 */
internal fun parseHostIp(host: String): HostIp? =
    if (':' in host) parseIpv6(host.removePrefix("[").removeSuffix("]")) else parseIpv4(host)

private fun parseIpv6(literal: String): HostIp? {
    // getByName only skips DNS for literals, so allow nothing but the characters of an IPv6 literal.
    val isLiteral = literal.isNotEmpty() && literal.all { it in HEX_DIGITS || it == ':' || it == '.' }
    val address = if (isLiteral) runCatching { InetAddress.getByName(literal) }.getOrNull() else null
    return when (address) {
        is Inet6Address -> HostIp.V6(address)
        is Inet4Address ->
            HostIp.V4(
                address.address.fold(0L) { acc, b ->
                    (acc shl Byte.SIZE_BITS) or
                        (b.toLong() and BYTE_MASK)
                },
            )
        else -> null
    }
}

private fun parseIpv4(host: String): HostIp.V4? {
    val numbers = host.trimEnd('.').split('.').map(::parseIpv4Number)
    val values = numbers.filterNotNull().takeIf { it.size == numbers.size && it.size <= IPV4_PARTS }
    return values?.let(::combineIpv4)
}

/** Leading parts are one byte each; the last part fills the remaining bytes (WHATWG IPv4 parser). */
private fun combineIpv4(values: List<Long>): HostIp.V4? {
    val leading = values.dropLast(1)
    val last = values.last()
    val valid = leading.all { it < BYTE_VALUES } && last < bytePower(IPV4_PARTS - leading.size)
    return if (valid) {
        HostIp.V4(leading.foldIndexed(last) { i, acc, part -> acc + part * bytePower(IPV4_PARTS - 1 - i) })
    } else {
        null
    }
}

private fun parseIpv4Number(part: String): Long? =
    when {
        part.isEmpty() -> null
        part.startsWith("0x", ignoreCase = true) -> part.drop(2).ifEmpty { "0" }.toLongOrNull(HEX_RADIX)
        part.length > 1 && part.startsWith("0") -> part.drop(1).toLongOrNull(OCTAL_RADIX)
        else -> part.toLongOrNull()
    }?.takeIf { it >= 0 }

private fun bytePower(exponent: Int): Long = (1..exponent).fold(1L) { acc, _ -> acc * BYTE_VALUES }

/**
 * Addresses that are not ordinary public hosts: private, loopback, link-local, shared (CGNAT),
 * benchmarking, multicast, broadcast and unspecified. IPv6 forms that carry an IPv4 address
 * (IPv4-compatible `::a.b.c.d` and NAT64 `64:ff9b::/96`) are judged by that address.
 */
internal fun HostIp.isPrivate(): Boolean =
    when (this) {
        is HostIp.V4 ->
            PRIVATE_V4.any { (network, bits) ->
                value shr (IPV4_BITS - bits) ==
                    network shr (IPV4_BITS - bits)
            }
        is HostIp.V6 ->
            address.isLoopbackAddress ||
                address.isAnyLocalAddress ||
                address.isLinkLocalAddress ||
                address.isSiteLocalAddress ||
                address.isMulticastAddress ||
                isUniqueLocal(address) ||
                embeddedIpv4(address)?.isPrivate() == true
    }

/** The IPv4 address in the last four bytes of an IPv4-compatible or NAT64 IPv6 address. */
private fun embeddedIpv4(address: Inet6Address): HostIp.V4? {
    val bytes = address.address
    val prefix = bytes.copyOfRange(0, IPV6_PREFIX_BYTES)
    val carriesIpv4 = prefix.contentEquals(IPV4_COMPATIBLE_PREFIX) || prefix.contentEquals(NAT64_PREFIX)
    return if (carriesIpv4) {
        HostIp.V4(
            bytes.copyOfRange(IPV6_PREFIX_BYTES, bytes.size).fold(0L) { acc, b ->
                (acc shl Byte.SIZE_BITS) or (b.toLong() and BYTE_MASK)
            },
        )
    } else {
        null
    }
}

private const val IPV6_PREFIX_BYTES = 12
private val IPV4_COMPATIBLE_PREFIX = ByteArray(IPV6_PREFIX_BYTES)

/** 64:ff9b::/96, the well-known NAT64 prefix (RFC 6052). */
private val NAT64_PREFIX = byteArrayOf(0, 0x64, 0xff.toByte(), 0x9b.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)

/** fc00::/7: the first seven bits are 1111110. */
private fun isUniqueLocal(address: Inet6Address): Boolean =
    (address.address[0].toInt() and UNIQUE_LOCAL_MASK) == UNIQUE_LOCAL_PREFIX

private const val UNIQUE_LOCAL_MASK = 0xFE
private const val UNIQUE_LOCAL_PREFIX = 0xFC

/** IPv4 networks treated as private, written as CIDR blocks and parsed with the same parser. */
private val PRIVATE_V4: List<Pair<Long, Int>> =
    listOf(
        "10.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "127.0.0.0/8",
        "169.254.0.0/16",
        "100.64.0.0/10",
        "0.0.0.0/8",
        "198.18.0.0/15",
        "224.0.0.0/4",
        "255.255.255.255/32",
    ).map { cidr ->
        val (address, bits) = cidr.split('/')
        checkNotNull(parseIpv4(address)).value to bits.toInt()
    }
