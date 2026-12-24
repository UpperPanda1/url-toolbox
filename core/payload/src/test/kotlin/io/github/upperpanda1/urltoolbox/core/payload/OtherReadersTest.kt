package io.github.upperpanda1.urltoolbox.core.payload

import com.google.zxing.BarcodeFormat
import com.google.zxing.Result
import com.google.zxing.client.result.AddressBookParsedResult
import com.google.zxing.client.result.EmailAddressParsedResult
import com.google.zxing.client.result.ParsedResult
import com.google.zxing.client.result.ResultParser
import com.google.zxing.client.result.SMSParsedResult
import com.google.zxing.client.result.TelParsedResult
import com.google.zxing.client.result.WifiParsedResult
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test

/**
 * What [PayloadWriter] writes, read by ZXing, which many scanner apps use. The round-trip tests only prove that our
 * writer and our own reader agree; both could be wrong in the same way.
 */
class OtherReadersTest {
    private inline fun <reified T : ParsedResult> read(payload: Payload): T =
        ResultParser.parseResult(Result(PayloadWriter.write(payload), null, null, BarcodeFormat.QR_CODE)) as T

    @Test
    fun wifi_everySpecialCharacter_isReadAsTyped() {
        val texts =
            listOf("Cafe Pixel", "ABCD", "a;b,c:d", "e\\f", "end\\", "\"quoted\"", "quo\"te", "ক্যাফে", " sp ace ")
        for (name in texts) {
            for (password in texts) {
                val read = read<WifiParsedResult>(Payload.Wifi(name, password, WifiSecurity.WPA, hidden = true))
                withClue("$name / $password") {
                    read.ssid shouldBe name
                    read.password shouldBe password
                    read.networkEncryption shouldBe "WPA"
                    read.isHidden shouldBe true
                }
            }
        }
    }

    /** Commas and semicolons are escaped in every value, links too (RFC 6350 §3.4), and readers take that off again. */
    @Test
    fun contact_commasAndSemicolons_areReadAsTyped() {
        val read =
            read<AddressBookParsedResult>(
                Payload.Contact(
                    name = "Ana Lima",
                    familyName = "Lima",
                    givenName = "Ana",
                    organization = "Pixel; Co, Ltd",
                    phones = listOf("+15550100,,12;3"),
                    emails = listOf("ana@example.org"),
                    urls = listOf("https://example.org/a,b;c?x=1"),
                ),
            )
        read.names.toList() shouldBe listOf("Ana Lima")
        read.org shouldBe "Pixel; Co, Ltd"
        read.phoneNumbers.toList() shouldBe listOf("+15550100,,12;3")
        read.emails.toList() shouldBe listOf("ana@example.org")
        read.urLs.toList() shouldBe listOf("https://example.org/a,b;c?x=1")
    }

    @Test
    fun email_subjectAndMessage_areReadAsTyped() {
        val read =
            read<EmailAddressParsedResult>(
                Payload.Email(
                    listOf("a+b@example.org", "c@example.org"),
                    subject = "Tea & cake + 1",
                    body = "Hi\nAnn? 100 % ক",
                ),
            )
        read.tos.toList() shouldBe listOf("a+b@example.org", "c@example.org")
        read.subject shouldBe "Tea & cake + 1"
        read.body shouldBe "Hi\r\nAnn? 100 % ক"
    }

    @Test
    fun phoneAndMessage_areReadAsTyped() {
        read<TelParsedResult>(Payload.Phone("+1-555-0100")).number shouldBe "+1-555-0100"
        val message = read<SMSParsedResult>(Payload.Sms(listOf("+15550100"), "Hi & bye + 1\nnext ক"))
        message.numbers.toList() shouldBe listOf("+15550100")
        message.body shouldBe "Hi & bye + 1\nnext ক"
    }
}
