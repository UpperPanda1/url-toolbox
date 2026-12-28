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
}
