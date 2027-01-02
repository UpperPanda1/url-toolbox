package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test

/** Payment codes, by the examples in their own documents (M7d plan, F10 and F11). */
class PaymentTest {
    private fun lines(vararg line: String) = line.joinToString("\n")

    private val girocode =
        arrayOf(
            "BCD",
            "001",
            "1",
            "SCT",
            "BHBLDEHHXXX",
            "Franz Musterm\u00E4nn",
            "DE71110220330123456789",
            "EUR12.3",
            "GDDS",
            "RF18539007547034",
        )

    // Bank transfer in Europe: EPC069-12 version 3.0, §2.3

    @Test
    fun epc_theExamplesOfTheGuidelines() {
        PayloadParser.parse(lines(*girocode)) shouldBe
            Payload.Payment(
                to = "Franz Musterm\u00E4nn",
                account = "DE71110220330123456789",
                amount = "12.3",
                currency = "EUR",
                about = "RF18539007547034",
            )
        PayloadParser.parse(
            lines(
                "BCD",
                "002",
                "2",
                "SCT",
                "",
                "Fran\u00E7ois D'Alsace S.A.",
                "FR1420041010050500013M02606",
                "EUR12.3",
                "",
                "",
                "Client:Marie Louise La Lune",
            ),
        ) shouldBe
            Payload.Payment(
                to = "Fran\u00E7ois D'Alsace S.A.",
                account = "FR1420041010050500013M02606",
                amount = "12.3",
                currency = "EUR",
                about = "Client:Marie Louise La Lune",
            )
    }

    @Test
    fun epc_windowsLines_noAmount_spacesInTheAccount() {
        PayloadParser.parse("BCD\r\n002\r\n1\r\nSCT\r\n\r\nRed Cross\r\nDE71 1102 2033 0123 4567 89") shouldBe
            Payload.Payment(to = "Red Cross", account = "DE71110220330123456789")
    }

    @Test
    fun epc_anAccountThatCantBe_isSaid() {
        PayloadParser.parse(lines(*girocode).replace("DE71", "DE72")) shouldBe
            Payload.Payment(
                to = "Franz Musterm\u00E4nn",
                account = "DE72110220330123456789",
                amount = "12.3",
                currency = "EUR",
                about = "RF18539007547034",
                isSound = false,
            )
    }

    @Test
    fun epc_whatDoesntFit_staysText() {
        fun with(
            line: Int,
            text: String,
        ) = lines(*girocode.mapIndexed { i, old -> if (i == line) text else old }.toTypedArray())
        for (text in listOf(
            "BCD",
            with(1, "003"),
            with(3, "INST?"),
            with(5, ""),
            with(6, "12345678"),
            with(7, "USD12.30"),
            with(7, "EUR12,30"),
            with(7, "EUR-5"),
            lines(*girocode) + "\n\n\nmore\nand more",
        )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
    }

    // Swiss QR-bill 2.3, annex A, example 2

    private val swiss =
        listOf(
            "SPC",
            "0200",
            "1",
            "CH4431999123000889012",
            "S",
            "Max Muster & S\u00F6hne",
            "Musterstrasse",
            "123",
            "8000",
            "Seldwyla",
            "CH",
            "",
            "",
            "",
            "",
            "",
            "",
            "",
            "1949.75",
            "CHF",
            "S",
            "Simon Muster",
            "Musterstrasse",
            "1",
            "8000",
            "Seldwyla",
            "CH",
            "QRR",
            "210000000003139471430009017",
            "Order from 15.10.2020",
            "EPD",
            "//S1/10/1234/11/201021/30/102673386/32/7.7/40/0:30",
            "eBill/B/simon.muster@example.com",
        )

    @Test
    fun swissBill_theExample_andOneWithoutAnAmount() {
        PayloadParser.parse(swiss.joinToString("\n")) shouldBe
            Payload.Payment(
                to = "Max Muster & S\u00F6hne",
                account = "CH4431999123000889012",
                amount = "1949.75",
                currency = "CHF",
                about = "210000000003139471430009017 \u00B7 Order from 15.10.2020",
            )
        val open =
            swiss.take(31).toMutableList().also {
                it[18] = ""
                it[28] = ""
                it[29] = ""
            }
        PayloadParser.parse(open.joinToString("\r\n")) shouldBe
            Payload.Payment(to = "Max Muster & S\u00F6hne", account = "CH4431999123000889012")
    }

    @Test
    fun swissBill_cutShortOrChanged_staysText() {
        for (text in listOf(
            swiss.take(20).joinToString("\n"),
            swiss.mapIndexed { i, s -> if (i == 30) "END" else s }.joinToString("\n"),
            swiss.mapIndexed { i, s -> if (i == 19) "USD" else s }.joinToString("\n"),
            swiss.mapIndexed { i, s -> if (i == 3) "DE71110220330123456789" else s }.joinToString("\n"),
        )) {
            PayloadParser.parse(text) shouldBe Payload.Text(text)
        }
    }

    // EMV: the example of Brazil's central bank for Pix (BR Code manual 2.0, May 2020)

    private val pix =
        "00020104141234567890123426580014BR.GOV.BCB.PIX0136123e4567-e12b-12d1-a456-42665544000027300012BR.COM.OUTRO" +
            "011001234567895204000053039865406123.455802BR5917NOME DO RECEBEDOR6008BRASILIA61087007490062190515" +
            "RP12345678-201980390012BR.COM.OUTRO01190123.ABCD.3456.WXYZ6304AD38"

    @Test
    fun emv_theExampleOfThePixManual() {
        PayloadParser.parse(pix) shouldBe
            Payload.Payment(
                to = "NOME DO RECEBEDOR",
                account = "123e4567-e12b-12d1-a456-426655440000",
                amount = "123.45",
                currency = "BRL",
                about = "RP12345678-2019",
                whole = pix,
            )
    }

    @Test
    fun emv_changedByOneLetter_isNotSound() {
        val changed = pix.replace("RECEBEDOR6", "RECEBEDOS6")
        (PayloadParser.parse(changed) as Payload.Payment).isSound shouldBe false
    }

    @Test
    fun emv_noAmount_noReference_unknownCurrency() {
        // "***" stands for "the payment app asks".
        val open = "00020126180014A.B.C.D.E.F.G.5204000053039995802XX5901N6001C62070503***6304"
        PayloadParser.parse(open + "0000") shouldBe
            Payload.Payment(to = "N", account = null, isSound = false, whole = open + "0000")
        val odd = "00020152040000530300154041.505802XX5901N6001C6304"
        PayloadParser.parse(odd + "0000") shouldBe
            Payload.Payment(
                to = "N",
                account = null,
                amount = "1.50",
                currency = "1",
                isSound = false,
                whole =
                    odd + "0000",
            )
    }

    @Test
    fun emv_whatDoesntFit_staysText() {
        for (text in listOf(
            "000201",
            "00020101021226",
            pix.dropLast(4),
            pix + "1",
            pix.replace("5917", "5999"),
            "0002 is a number",
            // Two names for who gets it.
            pix.replace("5917NOME DO RECEBEDOR", "5917NOME DO RECEBEDOR5901X"),
            "00020112345",
        )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
    }

    private fun field(
        name: String,
        value: String,
    ) = name + value.length.toString().padStart(2, '0') + value

    private fun emv(vararg schemes: String) =
        PayloadParser.parse(
            field("00", "01") + schemes.joinToString("") + field("53", "702") + field("59", "SHOP") + "63040000",
        ) as Payload.Payment

    /** What stands where differs from one country to the next, so only an account that is known to be one is shown. */
    @Test
    fun emv_theAccount_isOnlyShownForPix() {
        val payNow = field("26", field("00", "SG.PAYNOW") + field("01", "2") + field("02", "201403121W"))
        val vietQr = field("38", field("00", "A000000727") + field("01", field("00", "970416") + field("01", "257678")))
        val pixKey = field("27", field("00", "br.gov.bcb.pix") + field("01", "shop@example.com"))

        emv(payNow).account shouldBe null
        emv(vietQr).account shouldBe null
        emv(payNow, pixKey).account shouldBe "shop@example.com"
        // A Pix code whose key stands behind an address on the internet.
        emv(field("26", field("00", "BR.GOV.BCB.PIX") + field("25", "example.com/x")), vietQr).account shouldBe null
    }

    @Test
    fun emv_anAmountThatIsntTheWholePrice_orIsNone_staysText() {
        fun code(rest: String) = field("00", "01") + field("53", "702") + rest + field("59", "SHOP") + "63040000"
        // A fee on top, fixed or in per cent.
        for (rest in listOf(
            field("54", "10") + field("55", "02") + field("56", "5"),
            field("54", "10") + field("55", "03") + field("57", "5"),
            field("54", "1e5"),
            field("54", "1,000"),
        )) {
            withClue(rest) { PayloadParser.parse(code(rest)) shouldBe Payload.Text(code(rest)) }
        }
        // "01": the app asks whether to give a tip. And a number may end with its point.
        for (rest in listOf(field("54", "10") + field("55", "01"), field("54", "10."))) {
            withClue(rest) { (PayloadParser.parse(code(rest)) as Payload.Payment).amount shouldBe "10" }
        }
    }

    // Links that a payment app opens

    @Test
    fun upi_andBitcoin() {
        val upi = "upi://pay?pa=shop@upi&pn=Corner%20Shop&am=120.00&cu=INR&tn=Tea+for+two"
        PayloadParser.parse(upi) shouldBe
            Payload.Payment("Corner Shop", "shop@upi", "120.00", "INR", "Tea for two", uri = upi)
        PayloadParser.parse("UPI://PAY?pa=a@b") shouldBe Payload.Payment(null, "a@b", uri = "UPI://PAY?pa=a@b")
        val bitcoin =
            "bitcoin:175tWpb8K1S7NmH4Zx6rewF9WQrcZv245W?amount=20.3&label=Luke-Jr&message=Donation%20for%20project"
        PayloadParser.parse(bitcoin) shouldBe
            Payload.Payment(
                "Luke-Jr",
                "175tWpb8K1S7NmH4Zx6rewF9WQrcZv245W",
                "20.3",
                "BTC",
                "Donation for project",
                uri = bitcoin,
            )
    }

    @Test
    fun paymentLinks_withoutAnAccount_orWithAnAmountThatIsNone() {
        for (text in listOf(
            "upi://pay?pn=Shop",
            "upi://mandate?pa=a@b",
            "upi:",
            "bitcoin:",
            "bitcoin:?amount=1",
            "bitcoin:a b",
        )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
        val none = "upi://pay?pa=a@b&am=&cu=INR"
        PayloadParser.parse(none) shouldBe Payload.Payment(null, "a@b", uri = none)
    }

    /** The payment app gets the link as it is, so the card must not leave out what it can't read. */
    @Test
    fun paymentLinks_withMoreThanTheCardCanSay_stayText() {
        val coin = "bitcoin:175tWpb8K1S7NmH4Zx6rewF9WQrcZv245W"
        for (text in listOf("1e9", "-5", "50,000.00", "0x10", "5000.000000000").map { "upi://pay?pa=a@b&am=$it" } +
            listOf(
                "upi://pay?pa=a@b&am=1&cu=000",
                "upi://pay?pa=a@b#&am=900",
                "$coin?amount=1e5",
                // Another payment beside this one, which many wallets prefer.
                "$coin?amount=0.001&lightning=lnbc1xyz",
                "$coin?req-somethingnew=1",
            )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
    }

    /** Another app may take the second: then somebody else gets the money than the card said. */
    @Test
    fun paymentLinks_withTwoAnswersToOneQuestion_stayText() {
        for (text in listOf(
            "upi://pay?pa=shop@upi&pa=thief@upi",
            "upi://pay?pa=shop@upi&am=1&AM=900",
            "bitcoin:175tWpb8K1S7NmH4Zx6rewF9WQrcZv245W?amount=1&amount=2",
            "upi://pay?pa=shop@upi&am=1&" + (1..40).joinToString("&") { "x$it=1" } + "&pa=thief@upi",
            "upi://pay?pa=shop@upi&p%61=thief@upi",
        )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
    }

    @Test
    fun theLineThatNamesIt_isWhoGetsTheMoney() {
        PayloadParser.parse(lines(*girocode)).headline() shouldBe "Franz Musterm\u00E4nn"
        PayloadParser.parse("upi://pay?pa=a@b").headline() shouldBe "a@b"
    }
}
