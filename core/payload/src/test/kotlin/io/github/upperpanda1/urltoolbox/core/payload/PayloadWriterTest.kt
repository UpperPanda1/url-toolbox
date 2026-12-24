package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Contact
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Email
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Event
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Geo
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Wifi
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PayloadWriterTest {
    private fun write(p: Payload) = PayloadWriter.write(p)

    @Test
    fun write_wifi_asAndroidSettingsWritesIt() {
        write(Wifi("Home", "pa;ss", WifiSecurity.WPA, false)) shouldBe "WIFI:S:Home;T:WPA;P:pa\\;ss;;"
    }

    @Test
    fun write_wifi_eachSecurity() {
        write(Wifi("n", null, WifiSecurity.OPEN, false)) shouldBe "WIFI:S:n;T:nopass;;"
        write(Wifi("n", "p", WifiSecurity.WEP, false)) shouldBe "WIFI:S:n;T:WEP;P:p;;"
        write(Wifi("n", "p", WifiSecurity.WPA3, false)) shouldBe "WIFI:S:n;T:SAE;P:p;;"
        write(Wifi("n", "p", WifiSecurity.ENTERPRISE, false)) shouldBe "WIFI:S:n;T:WPA2-EAP;P:p;;"
    }

    @Test
    fun write_wifi_hiddenAndEveryEscape() {
        write(Wifi("a\\b;c,d:e\"f", null, WifiSecurity.OPEN, true)) shouldBe
            "WIFI:S:a\\\\b\\;c\\,d\\:e\\\"f;T:nopass;H:true;;"
    }

    @Test
    fun write_wifi_openNetworkDropsAPassword() {
        write(Wifi("n", "ignored", WifiSecurity.OPEN, false)) shouldBe "WIFI:S:n;T:nopass;;"
    }

    @Test
    fun write_contact_asVcard30() {
        val text =
            write(
                Contact(
                    name = "Sean Owen",
                    familyName = "Owen",
                    givenName = "Sean",
                    organization = "Acme; Ltd",
                    phones = listOf("+1 212"),
                    emails = listOf("s@example.com"),
                    note = "a\nb, c",
                ),
            )
        text shouldBe
            "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Owen;Sean;;;\r\nFN:Sean Owen\r\nORG:Acme\\; Ltd\r\n" +
            "TEL:+1 212\r\nEMAIL:s@example.com\r\nNOTE:a\\nb\\, c\r\nEND:VCARD\r\n"
    }

    /** vCard 3.0 asks for both N and FN (RFC 2426 §3.1). */
    @Test
    fun write_contactWithoutNameParts_stillHasAnNLine() {
        write(Contact(name = "Pixel Bakery", organization = "Pixel Bakery")) shouldBe
            "BEGIN:VCARD\r\nVERSION:3.0\r\nN:;;;;\r\nFN:Pixel Bakery\r\nORG:Pixel Bakery\r\nEND:VCARD\r\n"
    }

    @Test
    fun write_email_asMailtoWithCrlfBody() {
        write(Email(listOf("a@b.c", "x+y@z.w"), cc = listOf("c@d.e"), subject = "Hi & bye", body = "one\ntwo")) shouldBe
            "mailto:a@b.c,x%2By@z.w?cc=c@d.e&subject=Hi%20%26%20bye&body=one%0D%0Atwo"
    }

    @Test
    fun write_phoneAndSms() {
        write(Payload.Phone("+1 (212) 555-1212")) shouldBe "tel:+1%20(212)%20555-1212"
        write(Payload.Sms(listOf("+1555", "+1666"), "Hi there")) shouldBe "sms:+1555,+1666?body=Hi%20there"
        write(Payload.Sms(listOf("12345"))) shouldBe "sms:12345"
    }

    @Test
    fun write_geo_plainDecimalsAndLabel() {
        write(Geo(40.71872, -73.98905, 100.0, "Cafe Nord")) shouldBe "geo:40.71872,-73.98905,100.0?q=Cafe%20Nord"
        write(Geo(0.00001, 0.0)) shouldBe "geo:0.000010,0.0"
    }

    @Test
    fun write_event_eachTimeForm() {
        val text =
            write(
                Event(
                    summary = "Launch, v2",
                    start = EventTime.Day(LocalDate.of(2025, 3, 1)),
                    end = EventTime.InZone(LocalDateTime.of(2025, 3, 2, 18, 30, 5), "Europe/Paris"),
                    location = "Hall A",
                ),
            )
        text shouldBe
            "BEGIN:VEVENT\r\nSUMMARY:Launch\\, v2\r\nDTSTART;VALUE=DATE:20250301\r\n" +
            "DTEND;TZID=Europe/Paris:20250302T183005\r\nLOCATION:Hall A\r\nEND:VEVENT\r\n"
        write(Event("x", EventTime.Utc(LocalDateTime.of(2025, 1, 1, 9, 0)))) shouldBe
            "BEGIN:VEVENT\r\nSUMMARY:x\r\nDTSTART:20250101T090000Z\r\nEND:VEVENT\r\n"
        write(Event("x", EventTime.Floating(LocalDateTime.of(2025, 1, 1, 9, 0)))) shouldBe
            "BEGIN:VEVENT\r\nSUMMARY:x\r\nDTSTART:20250101T090000\r\nEND:VEVENT\r\n"
    }

    @Test
    fun write_textLinkAndProduct_areTheirContent() {
        write(Payload.Text("hello")) shouldBe "hello"
        write(Payload.Link("https://example.com")) shouldBe "https://example.com"
        write(Payload.Product("4006381333931", BarcodeFormat.EAN_13, true)) shouldBe "4006381333931"
    }
}
