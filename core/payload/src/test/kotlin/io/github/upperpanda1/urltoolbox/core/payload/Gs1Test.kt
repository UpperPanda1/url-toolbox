package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate

/** GS1 codes as the scanner's reader writes them, and as web links (GS1 Digital Link URI Syntax 1.7.0). */
class Gs1Test {
    private val today = LocalDate.of(2027, 1, 2)

    private fun scan(
        text: String,
        format: BarcodeFormat = BarcodeFormat.DATA_MATRIX,
    ) = PayloadParser.parse(text, format)

    private fun product(
        code: String,
        pack: PackData,
        format: BarcodeFormat = BarcodeFormat.DATA_MATRIX,
    ) = Payload.Product(code, format, checkDigitValid = true, pack = pack)

    @Test
    fun aPackage_numberDatesAndBatch_inAnyOrder() {
        val pack = PackData(useBy = LocalDate.of(2027, 12, 31), batch = "ABC123")
        for (text in listOf(
            "(01)09506000134352(17)271231(10)ABC123",
            "(10)ABC123(17)271231(01)09506000134352",
            "(17)271231(01)09506000134352(10)ABC123",
        )) {
            for (format in listOf(BarcodeFormat.DATA_MATRIX, BarcodeFormat.QR_CODE, BarcodeFormat.CODE_128)) {
                withClue("$text $format") { scan(text, format) shouldBe product("9506000134352", pack, format) }
            }
        }
    }

    @Test
    fun everythingShown_isRead() {
        scan("(01)09506000134352(11)261101(13)261102(15)270301(16)270228(17)270331(21)S-1/2(10)L(3103)000123") shouldBe
            product(
                "9506000134352",
                PackData(
                    made = LocalDate.of(2026, 11, 1),
                    packed = LocalDate.of(2026, 11, 2),
                    bestBefore = LocalDate.of(2027, 3, 1),
                    sellBy = LocalDate.of(2027, 2, 28),
                    useBy = LocalDate.of(2027, 3, 31),
                    batch = "L",
                    serial = "S-1/2",
                ),
            )
    }

    @Test
    fun day00_isTheEndOfTheMonth() {
        scan("(01)09506000134352(17)280200") shouldBe
            product("9506000134352", PackData(useBy = LocalDate.of(2028, 2, 29)))
    }

    /** GS1's rule: more than 50 years ahead of this one is the last century. */
    @Test
    fun theCentury_isTheNearest() {
        fun year(yy: String) = Gs1.date("${yy}0615", today)?.year
        year("27") shouldBe 2027
        year("77") shouldBe 2077
        year("78") shouldBe 1978
        year("99") shouldBe 1999
        year("00") shouldBe 2000
    }

    @Test
    fun theNumber_isShownAsItStandsUnderBars() {
        mapOf(
            "(01)09506000134352" to "9506000134352",
            "(01)00012345678905" to "012345678905",
            "(01)00000096385074" to "96385074",
            "(01)19506000134359" to "19506000134359",
        ).forEach { (text, code) -> withClue(text) { scan(text) shouldBe product(code, PackData()) } }
    }

    @Test
    fun whatDoesntFitExactly_staysText() {
        for (text in listOf(
            "(01)09506000134353",
            "(01)0950600013435",
            "(01)09506000134352(17)271331",
            "(01)09506000134352(17)2712",
            "(01)09506000134352 and more",
            "(17)271231(10)ABC123",
            "(00)395060001343520003",
            "(01)09506000134352(10)",
            "(01) the first point",
            "(01)09506000134352(17)271231(17)281231",
        )) {
            withClue(text) { scan(text) shouldBe Payload.Text(text) }
        }
    }

    @Test
    fun aWebLink_saysWhatThePackageSays() {
        fun pack(url: String) = Payload.Link(url).onThePackage()
        pack("https://id.gs1.org/01/09506000134352/10/ABC%2F123/21/12345?17=271231&linkType=all") shouldBe
            product(
                "9506000134352",
                PackData(useBy = LocalDate.of(2027, 12, 31), batch = "ABC/123", serial = "12345"),
                BarcodeFormat.QR_CODE,
            )
        pack("https://example.com/some/path/01/09506000134352")?.code shouldBe "9506000134352"
        pack("HTTPS://EXAMPLE.COM/01/09506000134352/?15=270301")?.pack shouldBe
            PackData(bestBefore = LocalDate.of(2027, 3, 1))
    }

    @Test
    fun otherLinks_sayNothingAboutAPackage() {
        for (url in listOf(
            "https://example.com/2026/01/12345678",
            "https://example.com/2026/01/09506000134353",
            "https://example.com/?u=/01/09506000134352",
            "https://example.com/#/01/09506000134352",
            "https://example.com/01",
            "https://example.com/",
        )) {
            withClue(url) { Payload.Link(url).onThePackage().shouldBeNull() }
        }
        // A broken date in a link takes nothing away from the rest.
        Payload.Link("https://id.gs1.org/01/09506000134352?17=999999").onThePackage()?.pack shouldBe PackData()
    }
}
