package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Contact
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Email
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Event
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Geo
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Link
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Phone
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Product
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Sms
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Text
import io.github.upperpanda1.urltoolbox.core.payload.Payload.Wifi
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PayloadParserTest {
    private fun parse(
        text: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ) = PayloadParser.parse(text, format)

    // Wi-Fi (ZXing wiki, AOSP Settings)

    @Test
    fun parse_wifi_zxingExample() {
        parse("WIFI:T:WPA;S:mynetwork;P:mypass;;") shouldBe Wifi("mynetwork", "mypass", WifiSecurity.WPA, false)
    }

    @Test
    fun parse_wifi_androidSettingsOrderAndHidden() {
        parse("WIFI:S:Home;T:SAE;P:pa\\;ss;H:true;;") shouldBe Wifi("Home", "pa;ss", WifiSecurity.WPA3, true)
    }

    @Test
    fun parse_wifi_securityNames() {
        fun security(t: String) = (parse("WIFI:S:n;T:$t;P:p;;") as Wifi).security
        security("WEP") shouldBe WifiSecurity.WEP
        security("wpa2") shouldBe WifiSecurity.WPA
        security("WPA2-EAP") shouldBe WifiSecurity.ENTERPRISE
        security("nopass") shouldBe WifiSecurity.OPEN
        security("SAE") shouldBe WifiSecurity.WPA3
    }

    @Test
    fun parse_wifi_noTypeOrNopass_isOpenWithoutPassword() {
        parse("WIFI:S:Cafe;;") shouldBe Wifi("Cafe", null, WifiSecurity.OPEN, false)
        parse("WIFI:S:Cafe;T:nopass;P:ignored;;") shouldBe Wifi("Cafe", null, WifiSecurity.OPEN, false)
    }

    @Test
    fun parse_wifi_quotedSsidAndPassword_areUnquoted() {
        parse("WIFI:S:\"ABCD\";T:WPA;P:\"1234\";;") shouldBe Wifi("ABCD", "1234", WifiSecurity.WPA, false)
    }

    @Test
    fun parse_wifi_withoutSsid_isText() {
        parse("WIFI:T:WPA;P:x;;").shouldBeInstanceOf<Text>()
    }

    @Test
    fun parse_wifi_prefixIsCaseInsensitive() {
        parse("wifi:S:n;;").shouldBeInstanceOf<Wifi>()
    }

    @Test
    fun parse_wifi_hiddenFalseOrPhase2Word_isNotHidden() {
        (parse("WIFI:S:n;H:false;;") as Wifi).hidden shouldBe false
        (parse("WIFI:S:n;T:WPA2-EAP;H:MSCHAPV2;;") as Wifi).hidden shouldBe false
    }

    // Contacts

    @Test
    fun parse_mecard_zxingExample() {
        parse(
            "MECARD:N:Owen,Sean;ADR:76 9th Avenue, 4th Floor, New York, NY 10011;" +
                "TEL:12125551212;EMAIL:srowen@example.com;;",
        ) shouldBe
            Contact(
                name = "Sean Owen",
                familyName = "Owen",
                givenName = "Sean",
                phones = listOf("12125551212"),
                emails = listOf("srowen@example.com"),
                address = "76 9th Avenue, 4th Floor, New York, NY 10011",
            )
    }

    @Test
    fun parse_mecard_repeatedFieldsAndNote() {
        val c = parse("MECARD:N:Kim;TEL:1;TEL:2;URL:https\\://a.example;NOTE:hi;ORG:Acme;;") as Contact
        c.name shouldBe "Kim"
        c.phones shouldBe listOf("1", "2")
        c.urls shouldBe listOf("https://a.example")
        c.note shouldBe "hi"
        c.organization shouldBe "Acme"
    }

    @Test
    fun parse_bizcard_zxingExample() {
        parse(
            "BIZCARD:N:Sean;X:Owen;T:Software Engineer;C:Google;A:76 9th Avenue, New York, NY 10011;" +
                "B:+12125551212;E:srowen@google.com;;",
        ) shouldBe
            Contact(
                name = "Sean Owen",
                familyName = "Owen",
                givenName = "Sean",
                organization = "Google",
                title = "Software Engineer",
                phones = listOf("+12125551212"),
                emails = listOf("srowen@google.com"),
                address = "76 9th Avenue, New York, NY 10011",
            )
    }

    @Test
    fun parse_vcard30_zxingExample() {
        val text =
            "BEGIN:VCARD\nVERSION:3.0\nN:Owen;Sean;;;\nFN:Sean Owen\nTITLE:Software Engineer\n" +
                "EMAIL;TYPE=INTERNET;TYPE=WORK;TYPE=PREF:srowen@google.com\n" +
                "URL;TYPE=Homepage:https://example.com\nEND:VCARD"
        parse(text) shouldBe
            Contact(
                name = "Sean Owen",
                familyName = "Owen",
                givenName = "Sean",
                title = "Software Engineer",
                emails = listOf("srowen@google.com"),
                urls = listOf("https://example.com"),
            )
    }

    @Test
    fun parse_vcard40_telUriAddressAndOrg() {
        val text =
            "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:Ana Ruiz\r\nORG:Acme;Research\r\n" +
                "TEL;VALUE=uri;TYPE=cell:tel:+34-600-000-000\r\n" +
                "ADR;TYPE=work:;;Calle Mayor 1;Madrid;;28013;Spain\r\nNOTE:Line one\\nLine two\r\nEND:VCARD\r\n"
        val c = parse(text) as Contact
        c.name shouldBe "Ana Ruiz"
        c.organization shouldBe "Acme"
        c.phones shouldBe listOf("+34-600-000-000")
        c.address shouldBe "Calle Mayor 1, Madrid, 28013, Spain"
        c.note shouldBe "Line one\nLine two"
    }

    @Test
    fun parse_vcard21_quotedPrintableName() {
        val text =
            "BEGIN:VCARD\nVERSION:2.1\nN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:M=C3=BCller;J=C3=BCrgen\n" +
                "TEL;CELL:0151\nEND:VCARD"
        val c = parse(text) as Contact
        c.familyName shouldBe "Müller"
        c.givenName shouldBe "Jürgen"
        c.name shouldBe "Jürgen Müller"
        c.phones shouldBe listOf("0151")
    }

    @Test
    fun parse_vcard_withNothingUseful_isText() {
        parse("BEGIN:VCARD\nVERSION:3.0\nEND:VCARD").shouldBeInstanceOf<Text>()
    }

    // Events

    @Test
    fun parse_vevent_zxingExample() {
        parse(
            "BEGIN:VEVENT\nSUMMARY:Summer+Vacation!\nDTSTART:20180601T070000Z\nDTEND:20180831T070000Z\nEND:VEVENT",
        ) shouldBe
            Event(
                summary = "Summer+Vacation!",
                start = EventTime.Utc(LocalDateTime.of(2018, 6, 1, 7, 0, 0)),
                end = EventTime.Utc(LocalDateTime.of(2018, 8, 31, 7, 0, 0)),
            )
    }

    @Test
    fun parse_vevent_insideVcalendar_allDayAndZoned() {
        val text =
            "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VEVENT\r\nSUMMARY:Launch\\, v2\r\n" +
                "DTSTART;VALUE=DATE:20250301\r\n" +
                "DTEND;TZID=Europe/Paris:20250302T183000\r\nLOCATION:Hall A\r\n" +
                "DESCRIPTION:Bring a badge\r\nEND:VEVENT\r\nEND:VCALENDAR"
        parse(text) shouldBe
            Event(
                summary = "Launch, v2",
                start = EventTime.Day(LocalDate.of(2025, 3, 1)),
                end = EventTime.InZone(LocalDateTime.of(2025, 3, 2, 18, 30, 0), "Europe/Paris"),
                location = "Hall A",
                description = "Bring a badge",
            )
    }

    /** Calendar apps add an alarm inside the event, with a text of its own. */
    @Test
    fun parse_vevent_alarmInsideIt_isNotTheEvent() {
        val alarm = "BEGIN:VALARM\nACTION:DISPLAY\nSUMMARY:Alarm\nDESCRIPTION:Reminder\nEND:VALARM"
        parse("BEGIN:VEVENT\n$alarm\nSUMMARY:Party\nLOCATION:Home\nEND:VEVENT") shouldBe
            Event(summary = "Party", start = null, location = "Home")
    }

    @Test
    fun parse_vevent_floatingTimeAndBareDate() {
        val e = parse("BEGIN:VEVENT\nSUMMARY:x\nDTSTART:20250101T090000\nDTEND:20250102\nEND:VEVENT") as Event
        e.start shouldBe EventTime.Floating(LocalDateTime.of(2025, 1, 1, 9, 0, 0))
        e.end shouldBe EventTime.Day(LocalDate.of(2025, 1, 2))
    }

    @Test
    fun parse_vevent_impossibleDate_isDroppedNotThrown() {
        val e = parse("BEGIN:VEVENT\nSUMMARY:x\nDTSTART:20251340T250000\nEND:VEVENT") as Event
        e.start shouldBe null
    }

    @Test
    fun parse_vevent_dayThatDoesNotExist_isDroppedNotRolledOver() {
        val e = parse("BEGIN:VEVENT\nSUMMARY:x\nDTSTART:20250230\nDTEND:20250228T240000\nEND:VEVENT") as Event
        e.start shouldBe null
        e.end shouldBe null
    }

    @Test
    fun parse_vevent_withoutSummaryOrStart_isText() {
        parse("BEGIN:VEVENT\nLOCATION:here\nEND:VEVENT").shouldBeInstanceOf<Text>()
    }

    // Email

    @Test
    fun parse_mailto_rfc6068Fields() {
        parse("mailto:someone@yoursite.com?cc=a@b.c,d@e.f&bcc=g@h.i&subject=Big%20News&body=Body%0D%0Aline") shouldBe
            Email(
                to = listOf("someone@yoursite.com"),
                cc = listOf("a@b.c", "d@e.f"),
                bcc = listOf("g@h.i"),
                subject = "Big News",
                body = "Body\nline",
            )
    }

    @Test
    fun parse_mailto_toFieldAddsAddresses_namesCaseInsensitive_plusKept() {
        parse("MAILTO:bill+ietf@example.org?TO=x@y.z&Subject=caf%C3%A9") shouldBe
            Email(to = listOf("bill+ietf@example.org", "x@y.z"), subject = "café")
    }

    @Test
    fun parse_mailto_subjectOnly_isAnEmail() {
        parse("mailto:?subject=hi") shouldBe Email(to = emptyList(), subject = "hi")
    }

    @Test
    fun parse_mailto_empty_isText() {
        parse("mailto:").shouldBeInstanceOf<Text>()
    }

    @Test
    fun parse_matmsg() {
        parse("MATMSG:TO:a@b.c;SUB:Hi;BODY:See you\\; soon;;") shouldBe
            Email(to = listOf("a@b.c"), subject = "Hi", body = "See you; soon")
    }

    // Phone and SMS

    @Test
    fun parse_tel() {
        parse("tel:+1-212-555-1212") shouldBe Phone("+1-212-555-1212")
        parse("TEL:%2B44%2020").shouldBe(Phone("+44 20"))
        parse("tel:").shouldBeInstanceOf<Text>()
    }

    @Test
    fun parse_smsUri_withBodyAndSeveralNumbers() {
        parse("sms:+15551212,+15553434?body=Hello%20there") shouldBe
            Sms(listOf("+15551212", "+15553434"), "Hello there")
    }

    @Test
    fun parse_smsLegacyColonBody_andSmsto() {
        parse("sms:+18005551212:This%20is%20my%20text%20message.") shouldBe
            Sms(listOf("+18005551212"), "This is my text message.")
        parse("SMSTO:12345:Hi: there") shouldBe Sms(listOf("12345"), "Hi: there")
        parse("mmsto:12345") shouldBe Sms(listOf("12345"), null)
    }

    @Test
    fun parse_sms_withoutNumber_isText() {
        parse("sms:?body=x").shouldBeInstanceOf<Text>()
    }

    // Location

    @Test
    fun parse_geo_rfc5870AndAltitude() {
        parse("geo:40.71872,-73.98905,100") shouldBe Geo(40.71872, -73.98905, 100.0)
        parse("geo:13.4125,103.8667;crs=wgs84;u=30") shouldBe Geo(13.4125, 103.8667)
    }

    @Test
    fun parse_geo_androidQueryLabel() {
        parse("geo:0,0?q=1600+Amphitheatre+Parkway") shouldBe Geo(0.0, 0.0, label = "1600 Amphitheatre Parkway")
    }

    /** Android's own form for a pin with a name: the place is in the question, whatever comes before it. */
    @Test
    fun parse_geo_androidQueryWithAPlaceInIt() {
        parse("geo:0,0?q=34.99,-106.61(Treasure)") shouldBe Geo(34.99, -106.61, label = "Treasure")
        parse("geo:0,0?q=34.99,-106.61%28My%20Treasure%29&z=11") shouldBe Geo(34.99, -106.61, label = "My Treasure")
        parse("geo:47.6,-122.3?q=47.6,-122.3") shouldBe Geo(47.6, -122.3)
        // Not a place on Earth, so it is a name.
        parse("geo:1,2?q=91,0(x)") shouldBe Geo(1.0, 2.0, label = "91,0(x)")
        parse("geo:0,0?q=10,20(Main) Street") shouldBe Geo(0.0, 0.0, label = "10,20(Main) Street")
        parse("geo:0,0?q=10,20(Cafe") shouldBe Geo(0.0, 0.0, label = "10,20(Cafe")
        parse("geo:1,2?q=10,20 Main Street") shouldBe Geo(1.0, 2.0, label = "10,20 Main Street")
    }

    @Test
    fun parse_geo_outOfRangeOrMalformed_isText() {
        parse("geo:91,0").shouldBeInstanceOf<Text>()
        parse("geo:0,181").shouldBeInstanceOf<Text>()
        parse("geo:1e3,2").shouldBeInstanceOf<Text>()
        parse("geo:abc").shouldBeInstanceOf<Text>()
    }

    @Test
    fun parse_geo_negativeZeroBecomesZero() {
        (parse("geo:-0,-0.0") as Geo).latitude.equals(0.0) shouldBe true
    }

    // Links

    @Test
    fun parse_links() {
        parse("https://example.com/a?b=c") shouldBe Link("https://example.com/a?b=c")
        parse("  HTTP://EXAMPLE.COM  ") shouldBe Link("HTTP://EXAMPLE.COM")
        parse("URLTO:google.com/m") shouldBe Link("google.com/m")
        parse("MEBKM:TITLE:News;URL:https\\://news.example;;") shouldBe Link("https://news.example")
    }

    @Test
    fun parse_linkWithSpaces_isTextSoTheEngineFindsTheLinkInside() {
        parse("Visit https://example.com today").shouldBeInstanceOf<Text>()
    }

    @Test
    fun parse_otherSchemes_areText() {
        parse("javascript:alert(1)").shouldBeInstanceOf<Text>()
        parse("market://details?id=x").shouldBeInstanceOf<Text>()
    }

    // Products (GS1 check digits, ZXing UPCEReader)

    @Test
    fun parse_ean13_validAndInvalidCheckDigit() {
        parse("4006381333931", BarcodeFormat.EAN_13) shouldBe Product("4006381333931", BarcodeFormat.EAN_13, true)
        parse("4006381333932", BarcodeFormat.EAN_13) shouldBe Product("4006381333932", BarcodeFormat.EAN_13, false)
    }

    @Test
    fun parse_ean8_and_upcA() {
        (parse("73513537", BarcodeFormat.EAN_8) as Product).checkDigitValid shouldBe true
        (parse("036000291452", BarcodeFormat.UPC_A) as Product).checkDigitValid shouldBe true
    }

    @Test
    fun parse_upcE_expandsToUpcA() {
        // 0 425261 4 -> 0 42100 00526 4 (last digit 1: the first two digits, the 1, four zeros, three digits).
        parse("04252614", BarcodeFormat.UPC_E) shouldBe Product("04252614", BarcodeFormat.UPC_E, true, "042100005264")
    }

    @Test
    fun parse_upcE_eachExpansionCase() {
        fun upcA(code: String) = (parse(code, BarcodeFormat.UPC_E) as Product).upcA
        upcA("01234505") shouldBe "012000003455"
        upcA("01234531") shouldBe "012300000451"
        upcA("01234544") shouldBe "012340000054"
        upcA("01234567") shouldBe "012345000067"
    }

    @Test
    fun parse_productWithWrongLengthOrLetters_isText() {
        parse("12345", BarcodeFormat.EAN_13).shouldBeInstanceOf<Text>()
        parse("40063813339X1", BarcodeFormat.EAN_13).shouldBeInstanceOf<Text>()
    }

    @Test
    fun parse_digitsInAQrCode_areTextNotAProduct() {
        parse("4006381333931", BarcodeFormat.QR_CODE).shouldBeInstanceOf<Text>()
    }

    // Limits and fallbacks

    @Test
    fun parse_plainText() {
        parse("hello") shouldBe Text("hello")
        parse("").type shouldBe ContentType.TEXT
    }

    @Test
    fun parse_overlongTypedCode_isTextUnparsed() {
        val text = "WIFI:S:" + "a".repeat(PayloadParser.MAX_CHARS) + ";;"
        parse(text) shouldBe Text(text)
    }

    @Test
    fun parse_listsAreCapped() {
        val text = "MECARD:N:x;" + (1..100).joinToString("") { "TEL:$it;" } + ";"
        (parse(text) as Contact).phones.size shouldBe PayloadParser.MAX_LIST
    }
}
