package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.matchers.shouldBe
import org.junit.Test

class HeadlineTest {
    private fun headline(text: String) = PayloadParser.parse(text).headline()

    @Test
    fun headline_namesEachKind() {
        headline("https://example.com/a") shouldBe "https://example.com/a"
        headline("\n  Table 12  \norder at the bar") shouldBe "Table 12"
        headline("MECARD:N:Lovelace,Ada;TEL:123;;") shouldBe "Ada Lovelace"
        headline("MECARD:TEL:123;;") shouldBe "123"
        headline("mailto:a@example.com?subject=Hi") shouldBe "a@example.com"
        headline("mailto:?subject=Hi") shouldBe "Hi"
        headline("tel:+431234") shouldBe "+431234"
        headline("smsto:+431234:Hello") shouldBe "+431234"
        headline("geo:48.8584,2.2945") shouldBe "48.8584, 2.2945"
        headline("BEGIN:VEVENT\nSUMMARY:Party\nDTSTART:20270101T200000\nEND:VEVENT") shouldBe "Party"
        headline("BEGIN:VEVENT\nDTSTART:20270101T200000\nEND:VEVENT") shouldBe null
    }

    @Test
    fun headline_wifi_isTheNetworkAndNeverThePassword() {
        headline("WIFI:S:Cafe;T:WPA;P:secret-word;;") shouldBe "Cafe"
    }

    @Test
    fun coordinates_tinyNumbers_arePlain() {
        Payload.Geo(0.00001, -0.5).coordinates shouldBe "0.00001, -0.5"
        Payload.Geo(100.0 / 4, 0.0).coordinates shouldBe "25, 0"
    }
}
