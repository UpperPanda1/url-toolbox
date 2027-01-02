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

    /** A page on somebody else's site: the register knows only that site, and needn't learn the page's name. */
    @Test
    fun addressFor_aPageOnASharedSite_isNull() {
        for (name in listOf("john-smith.blogspot.com", "foo.pages.dev", "shop.uk.com")) {
            withClue(name) { registers.addressFor(name).shouldBeNull() }
        }
        // Countries give out names below a second ending, too, and so may endings in other scripts.
        registers.addressFor("shop.com.br") shouldBe registers.addressFor("registro.br")
        registers.addressFor("a.b.xn--tckwe") shouldBe "https://tld-rdap.verisign.com/xn--tckwe/v1/"
    }

    @Test
    fun addressFor_nobodyToAsk_isNull() {
        val names = listOf("example.de", "localhost", "192.168.0.1", "[::1]", "", ".", "com", "example.com.", "a b.com")
        for (name in names) {
            withClue(name) { registers.addressFor(name).shouldBeNull() }
        }
    }
}
