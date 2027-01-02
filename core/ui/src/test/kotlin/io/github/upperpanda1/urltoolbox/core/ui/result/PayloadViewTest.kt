package io.github.upperpanda1.urltoolbox.core.ui.result

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate

class PayloadViewTest {
    private fun view(
        text: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ) = payloadView(PayloadParser.parse(text, format))!!

    private fun PayloadView.value(label: Int?) = rows.single { it.label == label }.value

    @Test
    fun link_hasItsOwnCard() {
        payloadView(Payload.Link("https://example.com")).shouldBeNull()
    }

    @Test
    fun wifi_hidesThePassword_andCopiesItAsASecret() {
        val view = view("WIFI:S:Cafe;T:WPA;P:secret-word;;")

        view.value(R.string.result_network) shouldBe RowValue.Plain("Cafe")
        view.value(R.string.result_security) shouldBe RowValue.Named(R.string.result_security_wpa)
        view.value(R.string.result_password) shouldBe RowValue.Secret("secret-word")
        view.copy shouldBe CopyText("secret-word", R.string.result_copy_password, secret = true)
        view.share.shouldBeNull()
    }

    @Test
    fun openWifi_saysAnyoneCanJoin_andCopiesTheName() {
        val view = view("WIFI:S:Cafe;T:nopass;;")

        view.value(R.string.result_security) shouldBe RowValue.Named(R.string.result_security_open)
        view.rows.none { it.label == R.string.result_password } shouldBe true
        view.copy shouldBe CopyText("Cafe", R.string.result_copy_name)
    }

    @Test
    fun contact_listsWhatItHas_andCopiesAllOfIt() {
        val view = view("MECARD:N:Lovelace,Ada;TEL:123;TEL:456;EMAIL:ada@example.com;;")

        view.rows.map { it.label } shouldBe listOf(R.string.result_name, R.string.result_phone, R.string.result_email)
        view.value(R.string.result_phone) shouldBe RowValue.Code("123\n456")
        view.copy.text shouldBe "Ada Lovelace\n123\n456\nada@example.com"
    }

    @Test
    fun placeThatIsAnAddress_hasNoPosition() {
        val view = view("geo:0,0?q=Main+Street+5")

        view.rows.map { it.label } shouldBe listOf(R.string.result_name)
        view.copy.text shouldBe "Main Street 5"
        // The real place at 0, 0 still has one.
        view("geo:0,0").copy.text shouldBe "0, 0"
    }

    /** A code can add people to an email; the reader must see all of them. */
    @Test
    fun email_showsEveryRecipient() {
        val view = view("mailto:a@example.com?cc=b@example.com&bcc=c@example.com&subject=Hi&body=There")

        view.value(R.string.result_to) shouldBe RowValue.Code("a@example.com")
        view.value(R.string.result_cc) shouldBe RowValue.Code("b@example.com")
        view.value(R.string.result_bcc) shouldBe RowValue.Code("c@example.com")
        view.copy.text shouldBe "a@example.com"
        view("mailto:?subject=Hi&body=There").copy.text shouldBe "Hi\nThere"
    }

    @Test
    fun smsAndPhone_copyWhatIsUseful() {
        view("tel:+431234").copy.text shouldBe "+431234"
        view("smsto:+431234:Hello").copy.text shouldBe "Hello"
        view("smsto:+431234").copy.text shouldBe "+431234"
    }

    @Test
    fun allDayEvent_endsOnItsLastDay() {
        fun days(
            start: String,
            end: String,
        ) = Payload.Event("Fair", EventTime.Day(LocalDate.parse(start)), EventTime.Day(LocalDate.parse(end)))

        // Calendars write the day after the last one.
        payloadView(days("2027-05-01", "2027-05-04"))!!.value(R.string.result_ends) shouldBe
            RowValue.Time(EventTime.Day(LocalDate.parse("2027-05-03")))
        payloadView(days("2027-05-01", "2027-05-02"))!!.rows.none { it.label == R.string.result_ends } shouldBe true
    }

    @Test
    fun product_withAWrongCheckDigit_saysSo() {
        view("4006381333931", BarcodeFormat.EAN_13).note.shouldBeNull()
        view("4006381333932", BarcodeFormat.EAN_13).note shouldBe R.string.result_bad_check_digit
        view("4006381333931", BarcodeFormat.EAN_13).share shouldBe "4006381333931"
    }

    @Test
    fun text_isCopiedAndSharedWhole() {
        val view = view("Table 12\norder at the bar")

        view.copy.text shouldBe "Table 12\norder at the bar"
        view.share shouldBe "Table 12\norder at the bar"
    }

    @Test
    fun mainAction_wifi_connectsOnlyWhereAndroidCan() {
        fun action(
            sdk: Int = 37,
            security: WifiSecurity = WifiSecurity.WPA,
            password: String? = "12345678",
            ssid: String = "Cafe",
        ) = Payload.Wifi(ssid, password, security, hidden = false).mainAction(sdk)
        val settings = PayloadAction.WifiSettings

        (action() is PayloadAction.Connect) shouldBe true
        (action(sdk = 30) is PayloadAction.Connect) shouldBe true
        action(sdk = 29) shouldBe settings
        action(security = WifiSecurity.WEP) shouldBe settings
        action(security = WifiSecurity.ENTERPRISE) shouldBe settings
        action(password = "1234567") shouldBe settings
        action(password = "x".repeat(64)) shouldBe settings
        action(password = null) shouldBe settings
        action(password = "p\u00E4ssw\u00F6rter") shouldBe settings
        (action(security = WifiSecurity.OPEN, password = null) is PayloadAction.Connect) shouldBe true
        (action(security = WifiSecurity.WPA3, password = "short") is PayloadAction.Connect) shouldBe true
        action(security = WifiSecurity.WPA3, password = null) shouldBe settings
        // 32 bytes is the limit, and these letters take two each.
        (action(ssid = "\u00E4".repeat(16)) is PayloadAction.Connect) shouldBe true
        action(ssid = "\u00E4".repeat(17)) shouldBe settings
    }

    /** The number of a misread code belongs to another product, or to none. */
    @Test
    fun mainAction_product_isASearch_unlessItWasMisread() {
        PayloadParser.parse("4006381333931", BarcodeFormat.EAN_13).mainAction(37) shouldBe
            PayloadAction.SearchWeb("4006381333931")
        PayloadParser.parse("4006381333932", BarcodeFormat.EAN_13).mainAction(37).shouldBeNull()
    }

    @Test
    fun search_isOfferedForWordsAPersonWouldType() {
        Payload.Text("  Table 12, order at the bar\n").search(null) shouldBe
            PayloadAction.SearchWeb("Table 12, order at the bar")
        Payload.Text("x".repeat(200)).search(null) shouldBe PayloadAction.SearchWeb("x".repeat(200))
        Payload.Text("x".repeat(201)).search(null).shouldBeNull()
        Payload.Text("first line\nsecond line").search(null).shouldBeNull()
        Payload.Text(" ").search(null).shouldBeNull()
        Payload.Phone("123").search(null).shouldBeNull()
    }

    @Test
    fun mainAction_eventWithoutATime_hasNone() {
        Payload.Event("Party", start = null).mainAction(37).shouldBeNull()
        Payload.Text("x").mainAction(37).shouldBeNull()
    }

    private val today = LocalDate.of(2027, 1, 2)

    private fun onThatDay(
        text: String,
        format: BarcodeFormat = BarcodeFormat.DATA_MATRIX,
    ) = payloadView(PayloadParser.parse(text, format), today)!!

    @Test
    fun loginKey_isHidden_andCopiedAsASecret_andNeverShared() {
        val view = view("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP")

        view.rows shouldBe
            listOf(
                PayloadRow(R.string.result_for, RowValue.Plain("Example")),
                PayloadRow(R.string.result_account, RowValue.Plain("alice")),
                PayloadRow(R.string.result_key, RowValue.Secret("JBSWY3DPEHPK3PXP")),
            )
        view.copy shouldBe CopyText("JBSWY3DPEHPK3PXP", R.string.result_copy_key, secret = true)
        view.share.shouldBeNull()
        view.note.shouldBeNull()
        val all = view("otpauth-migration://offline?data=abc")
        all.copy shouldBe CopyText("otpauth-migration://offline?data=abc", R.string.result_copy_key, secret = true)
        all.note shouldBe R.string.result_several_keys
        all.rows shouldBe emptyList()
    }

    @Test
    fun esim_hidesItsCode_andCopiesWhatAndroidAsksFor() {
        val view = view("LPA:1\$rsp.example.com\$JQ-209U6H")

        view.value(R.string.result_provider) shouldBe RowValue.Code("rsp.example.com")
        view.value(R.string.result_code) shouldBe RowValue.Secret("JQ-209U6H")
        view.copy shouldBe CopyText("LPA:1\$rsp.example.com\$JQ-209U6H", R.string.result_copy_code, secret = true)
        view.share.shouldBeNull()
        view("LPA:1\$rsp.example.com\$").rows.map { it.label } shouldBe listOf(R.string.result_provider)
    }

    @Test
    fun aCodeThatForwardsCalls_saysWhereTo_beforeTheKeys() {
        val view = view("tel:**21*15551234567%23")

        view.name shouldBe R.string.kind_service_code
        view.warning shouldBe
            PayloadWarning(R.string.result_forwards_title, R.string.result_forwards_text, "15551234567")
        val other = view("tel:*%2306%23")
        other.name shouldBe R.string.kind_service_code
        other.warning.shouldBeNull()
        other.note shouldBe R.string.result_service_code
        view("tel:+431234").let { listOf(it.name, it.warning, it.note) } shouldBe listOf(null, null, null)
    }

    @Test
    fun aPackage_saysDatesAndBatch_andWhenItsDateHasPassed() {
        val view = onThatDay("(01)09506000134352(15)270301(17)271231(10)ABC(21)7")

        view.rows shouldBe
            listOf(
                PayloadRow(null, RowValue.Code("9506000134352")),
                PayloadRow(R.string.result_use_by, RowValue.Time(EventTime.Day(LocalDate.of(2027, 12, 31)))),
                PayloadRow(R.string.result_best_before, RowValue.Time(EventTime.Day(LocalDate.of(2027, 3, 1)))),
                PayloadRow(R.string.result_batch, RowValue.Code("ABC")),
                PayloadRow(R.string.result_serial, RowValue.Code("7")),
            )
        view.copy.text shouldBe "9506000134352"
        view.note.shouldBeNull()
        onThatDay("(01)09506000134352(17)270102").note.shouldBeNull()
        onThatDay("(01)09506000134352(17)270101").note shouldBe R.string.result_use_by_passed
        // "Best before" isn't a date after which something is bad.
        onThatDay("(01)09506000134352(15)260101").note.shouldBeNull()
    }

    private val bill = "BCD\n002\n1\nSCT\n\nFranz Mustermann\nDE71110220330123456789\nEUR12.3\n\n\nInvoice 7"

    @Test
    fun aPayment_saysWhoGetsHowMuch_andThatItShouldBeCompared() {
        val view = view(bill)

        view.rows shouldBe
            listOf(
                PayloadRow(R.string.result_to, RowValue.Plain("Franz Mustermann")),
                PayloadRow(R.string.result_account, RowValue.Code("DE71 1102 2033 0123 4567 89")),
                PayloadRow(R.string.result_amount, RowValue.Plain("12.3 EUR")),
                PayloadRow(R.string.result_for, RowValue.Plain("Invoice 7")),
            )
        view.copy shouldBe CopyText("DE71110220330123456789", R.string.result_copy_account)
        view.note shouldBe R.string.result_compare
        view("upi://pay?pa=shop@upi").let {
            it.rows shouldBe listOf(PayloadRow(R.string.result_account, RowValue.Code("shop@upi")))
            it.copy shouldBe CopyText("shop@upi", R.string.result_copy_account)
            // "Open payment app" stands there already, and three long keys need two lines.
            it.share.shouldBeNull()
        }
    }

    /** Nothing that looks like the thing to do stands under a code that is wrong. */
    @Test
    fun aPaymentThatCantBeRight_saysSo_andOffersNoAccount() {
        val view = view(bill.replace("DE71", "DE72"))

        view.warning shouldBe PayloadWarning(R.string.result_dont_pay, R.string.result_wrong_account)
        view.note.shouldBeNull()
        view.copy.label shouldBe R.string.link_copy
        view.share.shouldBeNull()
        view("00020152040000530398654041.505802BR5901N6001C63040000").warning shouldBe
            PayloadWarning(R.string.result_dont_pay, R.string.result_wrong_code)
    }

    /** Pix and others are paid by pasting the whole code into the bank's app. */
    @Test
    fun anEmvCode_isCopiedWhole() {
        val code =
            "00020104141234567890123426580014BR.GOV.BCB.PIX0136123e4567-e12b-12d1-a456-426655440000" +
                "27300012BR.COM.OUTRO" +
                "011001234567895204000053039865406123.455802BR5917NOME DO RECEBEDOR6008BRASILIA61087007490062190515" +
                "RP12345678-201980390012BR.COM.OUTRO01190123.ABCD.3456.WXYZ6304AD38"
        view(code).copy shouldBe CopyText(code, R.string.result_copy_code)
    }

    @Test
    fun aBoardingPass_saysEachFlight() {
        val view = onThatDay("M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 100", BarcodeFormat.PDF_417)

        view.rows shouldBe
            listOf(
                PayloadRow(R.string.result_name, RowValue.Plain("LUC DESMARAIS")),
                PayloadRow(R.string.result_flight, RowValue.Plain("AC 834")),
                PayloadRow(R.string.result_route, RowValue.Plain("YUL \u2013 FRA")),
                PayloadRow(R.string.result_date, RowValue.DayOfYear(LocalDate.of(2026, 11, 22))),
                PayloadRow(R.string.result_seat, RowValue.Plain("1A")),
            )
        view.share.shouldBeNull()
    }
}
