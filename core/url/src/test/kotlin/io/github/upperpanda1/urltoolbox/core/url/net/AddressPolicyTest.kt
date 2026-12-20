package io.github.upperpanda1.urltoolbox.core.url.net

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.net.InetAddress

class AddressPolicyTest {
    private fun address(literal: String) = InetAddress.getByName(literal)

    @Test
    fun publicOnly_refusesPrivateAndLocalAddresses() {
        for (literal in listOf(
            "127.0.0.1",
            "10.1.2.3",
            "172.16.0.1",
            "192.168.1.1",
            "100.64.0.1",
            "169.254.1.1",
            "0.0.0.0",
            "224.0.0.1",
            "255.255.255.255",
            "198.18.0.1",
            "::1",
            "fe80::1",
            "fc00::1",
            "ff02::1",
            "::ffff:192.168.1.1",
            "64:ff9b::a00:1",
        )) {
            check(!PublicAddressesOnly.allows(address(literal))) { "$literal should be refused" }
        }
    }

    @Test
    fun publicOnly_allowsPublicAddresses() {
        for (literal in listOf("8.8.8.8", "1.1.1.1", "2606:4700::1111", "64:ff9b::808:808")) {
            check(PublicAddressesOnly.allows(address(literal))) { "$literal should be allowed" }
        }
    }

    @Test
    fun blockedLiteral_readsEveryIpv4Form() {
        for (host in listOf("127.0.0.1", "0x7f.1", "2130706433", "017700000001", "127.1", "[::1]", "::1")) {
            hostIsBlockedLiteral(host, PublicAddressesOnly) shouldBe true
        }
    }

    @Test
    fun blockedLiteral_publicLiteralAndNames_areNotBlocked() {
        for (host in listOf("8.8.8.8", "[2606:4700::1111]", "example.com", "localhost", "printer.local")) {
            hostIsBlockedLiteral(host, PublicAddressesOnly) shouldBe false
        }
    }

    @Test
    fun blockedLiteral_followsTheGivenPolicy() {
        val allowAll = AddressPolicy { true }
        hostIsBlockedLiteral("127.0.0.1", allowAll) shouldBe false
    }
}
