package io.github.upperpanda1.urltoolbox.core.url

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class RegistersTest {
    private val registers = Registers()

    @Test
    fun addressFor_goesByTheLastLabel() {
        registers.addressFor("example.com") shouldBe "https://rdap.verisign.com/com/v1/"
        registers.addressFor("bbc.co.uk") shouldBe "https://rdap.nominet.uk/uk/"
        registers.addressFor("com.net") shouldBe "https://rdap.verisign.com/net/v1/"
    }

    @Test
    fun addressFor_capitalsAndInternationalEndings_areFound() {
        registers.addressFor("EXAMPLE.COM") shouldBe "https://rdap.verisign.com/com/v1/"
        // .コム, Verisign's own .com in Japanese.
        registers.addressFor("xn--example.xn--tckwe") shouldBe "https://tld-rdap.verisign.com/xn--tckwe/v1/"
    }

    @Test
    fun addressFor_nobodyToAsk_isNull() {
        val names = listOf("example.de", "localhost", "192.168.0.1", "[::1]", "", ".", "com", "example.com.", "a b.com")
        for (name in names) {
            withClue(name) { registers.addressFor(name).shouldBeNull() }
        }
    }
}
