package io.github.upperpanda1.urltoolbox.feature.generator

import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.payload.PayloadWriter
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** From the fields of a form to what the code says (ui-build-plan.md §8.4). */
class CodeFormsTest {
    private fun forms(vararg texts: Pair<FormField, String>) =
        texts.fold(CodeForms()) { forms, (field, text) -> forms.with(field, text) }

    private fun wifi(
        name: String,
        password: String = "",
    ) = forms(FormField.NETWORK to name, FormField.PASSWORD to password).payload(CodeKind.WIFI)

    private fun contact(vararg texts: Pair<FormField, String>) = forms(*texts).payload(CodeKind.CONTACT)

    private fun phone(text: String) = forms(FormField.NUMBER to text).payload(CodeKind.PHONE)

    @Test
    fun payload_wifiWithPassword_isWpa() {
        wifi("Cafe Pixel", "lemon-tart") shouldBe Payload.Wifi("Cafe Pixel", "lemon-tart", WifiSecurity.WPA, false)
    }

    /** Android refuses a code that names a security type and has no password. */
    @Test
    fun payload_wifiWithoutPassword_isAnOpenNetwork() {
        wifi("Cafe Pixel") shouldBe Payload.Wifi("Cafe Pixel", null, WifiSecurity.OPEN, false)
    }

    @Test
    fun payload_wifiHidden_saysSo() {
        val forms = forms(FormField.NETWORK to "Cafe Pixel").copy(hiddenNetwork = true)
        forms.payload(CodeKind.WIFI) shouldBe Payload.Wifi("Cafe Pixel", null, WifiSecurity.OPEN, true)
    }

    /** Keyboards add a space after a word they complete; in a password a space can be meant. */
    @Test
    fun payload_wifi_nameLosesSpacesAtItsEnds_passwordKeepsThem() {
        wifi(" Cafe Pixel ", " lemon tart ") shouldBe
            Payload.Wifi("Cafe Pixel", " lemon tart ", WifiSecurity.WPA, false)
    }

    @Test
    fun with_passwordPastedWithALineBreak_losesOnlyTheBreak() {
        forms(FormField.PASSWORD to "lemon-tart \r\n")[FormField.PASSWORD] shouldBe "lemon-tart "
    }

    @Test
    fun with_oneLineField_turnsLineBreaksInsideIntoSpaces_messagesKeepThem() {
        forms(FormField.COMPANY to "Pixel\nBakery")[FormField.COMPANY] shouldBe "Pixel Bakery"
        forms(FormField.SMS_BODY to "Hi\nAnna\n")[FormField.SMS_BODY] shouldBe "Hi\nAnna\n"
        forms(FormField.MAIL_BODY to "Hi\r\nAnna\rLima")[FormField.MAIL_BODY] shouldBe "Hi\nAnna\nLima"
    }

    @Test
    fun payload_contact_hasEveryField() {
        contact(
            FormField.FIRST_NAME to "Ana ",
            FormField.LAST_NAME to "Lima",
            FormField.PHONE to "+1 555 0100",
            FormField.EMAIL to " ana@example.org",
            FormField.COMPANY to "Pixel Bakery",
            FormField.WEBSITE to "example.org",
        ) shouldBe
            Payload.Contact(
                name = "Ana Lima",
                familyName = "Lima",
                givenName = "Ana",
                organization = "Pixel Bakery",
                phones = listOf("+15550100"),
                emails = listOf("ana@example.org"),
                urls = listOf("https://example.org"),
            )
    }

    /** Not a number to dial, but the reader's own words: they stay as typed instead of being pulled together. */
    @Test
    fun payload_contactPhoneWithWords_staysAsTyped() {
        fun phoneOf(text: String) =
            (contact(FormField.COMPANY to "x", FormField.PHONE to text) as Payload.Contact).phones
        phoneOf(" +1 555 0100 ext 5 ") shouldBe listOf("+1 555 0100 ext 5")
        phoneOf("+1 555 0100 or 0101") shouldBe listOf("+1 555 0100 or 0101")
        phoneOf("+1 555 0100") shouldBe listOf("+15550100")
        phoneOf("  ") shouldBe emptyList()
    }

    @Test
    fun payload_contactWithOneName_leavesTheOtherOut() {
        contact(FormField.LAST_NAME to "Lima") shouldBe Payload.Contact("Lima", familyName = "Lima")
        contact(FormField.FIRST_NAME to "Ana") shouldBe Payload.Contact("Ana", givenName = "Ana")
    }

    /** A card without a name is shown without one, or not at all, by other apps. */
    @Test
    fun payload_contactWithOnlyACompany_isCalledAfterIt() {
        contact(FormField.COMPANY to "Pixel Bakery") shouldBe
            Payload.Contact("Pixel Bakery", organization = "Pixel Bakery")
    }

    @Test
    fun payload_website_getsHttpsOnlyWhenItHasNoScheme() {
        fun website(text: String) =
            (contact(FormField.COMPANY to "x", FormField.WEBSITE to text) as Payload.Contact).urls.single()
        website("example.org/a?b=1") shouldBe "https://example.org/a?b=1"
        website("example.org:8080") shouldBe "https://example.org:8080"
        website("example.org/go?u=https://a.example") shouldBe "https://example.org/go?u=https://a.example"
        website("http://example.org") shouldBe "http://example.org"
        website("HTTPS://example.org") shouldBe "HTTPS://example.org"
    }

    @Test
    fun payload_email_hasSubjectAndMessage() {
        forms(
            FormField.MAIL_TO to "ann@example.org",
            FormField.SUBJECT to "Tea",
            FormField.MAIL_BODY to "Hi\nAnn",
        ).payload(CodeKind.EMAIL) shouldBe Payload.Email(listOf("ann@example.org"), subject = "Tea", body = "Hi\nAnn")
    }

    @Test
    fun payload_emailToSeveral_isAList() {
        forms(FormField.MAIL_TO to "ann@example.org, bob@example.org;eve@example.org").payload(CodeKind.EMAIL) shouldBe
            Payload.Email(listOf("ann@example.org", "bob@example.org", "eve@example.org"))
    }

    /** As they are copied from a page or a mail program. */
    @Test
    fun payload_addressesCopiedWithTheirWrapping_loseIt() {
        listOf("mailto:ann@example.org", "MAILTO:ann@example.org", "<ann@example.org>", "\u200Eann@example.org\u200E")
            .forEach {
                withClue(it) {
                    forms(FormField.MAIL_TO to it).payload(CodeKind.EMAIL) shouldBe
                        Payload.Email(listOf("ann@example.org"))
                    contact(FormField.COMPANY to "x", FormField.EMAIL to it) shouldBe
                        Payload.Contact("x", organization = "x", emails = listOf("ann@example.org"))
                }
            }
    }

    @Test
    fun payload_messageToSeveral_isAList() {
        forms(FormField.SMS_TO to "+1 555 0100, +1 555 0101;").payload(CodeKind.MESSAGE) shouldBe
            Payload.Sms(listOf("+15550100", "+15550101"))
    }

    @Test
    fun payload_phone_canBeDialled() {
        phone("+1 (555) 010-0100") shouldBe Payload.Phone("+1(555)010-0100")
        phone("*#06#") shouldBe Payload.Phone("*#06#")
        phone("০১৭১১ ০০০০০০") shouldBe Payload.Phone("01711000000")
        withClue("direction marks around it, a long dash and a no-break space, as copied from other apps") {
            phone("\u202A+1\u00A0555\u20130100\u202C") shouldBe Payload.Phone("+1555-0100")
        }
    }

    @Test
    fun payload_message_hasNumberAndText() {
        val number = FormField.SMS_TO to "+1 555 0100"
        forms(number, FormField.SMS_BODY to " Table for two? ").payload(CodeKind.MESSAGE) shouldBe
            Payload.Sms(listOf("+15550100"), "Table for two?")
        forms(number, FormField.SMS_BODY to " \n").payload(CodeKind.MESSAGE) shouldBe Payload.Sms(listOf("+15550100"))
    }

    @Test
    fun payload_tooLittle_isNull() {
        CodeKind.entries.forEach { withClue(it) { CodeForms().payload(it) shouldBe null } }
        wifi(" ", "lemon-tart") shouldBe null
        contact(FormField.PHONE to "+1 555 0100", FormField.EMAIL to "ana@example.org") shouldBe null
        listOf("ann", "ann@", "@example.org", "ann@example.org, bob", " , ").forEach {
            withClue(it) { forms(FormField.MAIL_TO to it).payload(CodeKind.EMAIL) shouldBe null }
        }
        listOf(
            "+",
            "call me",
            "Ann 555",
            "+1 555 0100 +1 555 0101",
        ).forEach { withClue(it) { phone(it) shouldBe null } }
        forms(FormField.SMS_BODY to "Hi").payload(CodeKind.MESSAGE) shouldBe null
        forms(FormField.SMS_TO to "+1 555 0100, Ann").payload(CodeKind.MESSAGE) shouldBe null
    }

    @Test
    fun without_emptiesOneForm() {
        val forms =
            forms(FormField.NETWORK to "Cafe Pixel", FormField.COMPANY to "Pixel Bakery").copy(hiddenNetwork = true)
        forms.without(CodeKind.WIFI) shouldBe forms(FormField.COMPANY to "Pixel Bakery")
        forms.without(CodeKind.CONTACT) shouldBe forms(FormField.NETWORK to "Cafe Pixel").copy(hiddenNetwork = true)
    }

    /** Anything printed about a form can end up in a log. */
    @Test
    fun toString_hasNothingThatWasTyped() {
        forms(FormField.PASSWORD to "lemon-tart").toString() shouldNotContain "lemon"
        MakeCodeEvent.FieldChanged(FormField.PASSWORD, "lemon-tart").toString() shouldNotContain "lemon"
    }

    /** What is written reads back as the same fields, whatever was typed. */
    @Test
    fun payload_anyText_readsBackAsTheSameFields() {
        val letters = "abcXYZ019 \\;,:\"=?&%+#/@.-_'éü漢ক০\n\r\t\u200E\u00A0\u2028\u0085".toList()
        val text = Arb.list(Arb.element(letters), 0..20).map { it.joinToString("") }
        val made = mutableSetOf<CodeKind>()
        runBlocking<Unit> {
            checkAll(2_000, Arb.list(text, FormField.entries.size..FormField.entries.size)) { texts ->
                val forms = forms(*FormField.entries.zip(texts).toTypedArray())
                for (kind in CodeKind.entries) {
                    val payload = forms.payload(kind) ?: continue
                    PayloadParser.parse(PayloadWriter.write(payload)) shouldBe payload
                    made += kind
                }
            }
        }
        made shouldBe CodeKind.entries.toSet() - CodeKind.TEXT
    }
}
