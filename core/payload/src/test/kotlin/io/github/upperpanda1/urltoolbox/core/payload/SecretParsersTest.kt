package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test

/** Login keys (Google Authenticator's key URI format) and eSIM codes (GSMA SGP.22 §4.1). */
class SecretParsersTest {
    private fun key(
        issuer: String?,
        account: String?,
        uri: String,
    ) = Payload.LoginKey(issuer, account, SECRET, uri)

    @Test
    fun loginKey_labelAndIssuer_inEveryWayTheyAreWritten() {
        mapOf(
            "otpauth://totp/Example:alice@example.com?secret=$SECRET&issuer=Example" to
                ("Example" to "alice@example.com"),
            "otpauth://totp/Example%3A%20alice?secret=$SECRET" to ("Example" to "alice"),
            "otpauth://totp/ACME%20Co:john?issuer=ACME%20Co&secret=$SECRET&digits=8" to ("ACME Co" to "john"),
            "otpauth://totp/alice?secret=$SECRET&issuer=A%26B" to ("A&B" to "alice"),
            "otpauth://totp/alice?secret=$SECRET" to (null to "alice"),
            "otpauth://totp/?secret=$SECRET&issuer=Example" to ("Example" to null),
            "otpauth://totp?secret=$SECRET" to (null to null),
            "otpauth://hotp/alice?counter=3&secret=$SECRET" to (null to "alice"),
            // It stays a key, and hidden, however odd it is written.
            "otpauth://totp/alice?secret=$SECRET&secret=OTHER" to (null to "alice"),
            "OTPAUTH://TOTP/alice?SECRET=$SECRET" to (null to "alice"),
            "otpauth://totp/alice?issuer=Flat#3&secret=$SECRET" to ("Flat#3" to "alice"),
            "otpauth:totp/alice?secret=$SECRET" to (null to "alice"),
            "otpauth://totp/alice?s%65cret=$SECRET" to (null to "alice"),
            // The issuer as a parameter is the newer way, and wins.
            "otpauth://totp/Old:alice?secret=$SECRET&issuer=New" to ("New" to "alice"),
        ).forEach { (uri, who) ->
            withClue(uri) { PayloadParser.parse(uri) shouldBe key(who.first, who.second, uri) }
        }
    }

    /** Many keys in one code; taking it apart is for the app that reads it. */
    @Test
    fun loginKey_exportOfAnAuthenticator_isOneToo() {
        val uri = "otpauth-migration://offline?data=CjEKCkhlbGxvId6tvu8SGEV4"
        PayloadParser.parse(uri) shouldBe Payload.LoginKey(null, null, "CjEKCkhlbGxvId6tvu8SGEV4", uri)
    }

    @Test
    fun loginKey_withoutASecret_isText() {
        for (text in listOf(
            "otpauth://totp/alice?issuer=x",
            "otpauth://totp/alice?secret=",
            "otpauth:",
            "otpauth-migration://offline",
        )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
    }

    @Test
    fun esim_providerAndCode() {
        fun esim(text: String) = PayloadParser.parse(text)
        esim("LPA:1\$rsp.example.com\$JQ-209U6H-6I82J5") shouldBe
            Payload.Esim("rsp.example.com", "JQ-209U6H-6I82J5", "LPA:1\$rsp.example.com\$JQ-209U6H-6I82J5")
        // The eSIM is found by the phone's own number, or needs a second code from a letter.
        esim("LPA:1\$rsp.example.com\$") shouldBe Payload.Esim("rsp.example.com", null, "LPA:1\$rsp.example.com\$")
        esim("lpa:1\$rsp.example.com\$A-1\$1.3.6.1\$1") shouldBe
            Payload.Esim("rsp.example.com", "A-1", "lpa:1\$rsp.example.com\$A-1\$1.3.6.1\$1")
    }

    @Test
    fun esim_anythingElseWithThatPrefix_isText() {
        for (text in listOf(
            "LPA:",
            "LPA:1",
            "LPA:1\$\$code",
            "LPA:2\$rsp.example.com\$code",
            "LPA:1\$not a host\$code",
        )) {
            withClue(text) { PayloadParser.parse(text) shouldBe Payload.Text(text) }
        }
    }

    @Test
    fun secrets_areOnlyThese_andNeverInTheLineThatNamesThem() {
        val loginKey = PayloadParser.parse("otpauth://totp/Example:alice?secret=$SECRET")
        val esim = PayloadParser.parse("LPA:1\$rsp.example.com\$JQ-209U6H")
        loginKey.isSecret shouldBe true
        esim.isSecret shouldBe true
        loginKey.headline() shouldBe "Example \u00B7 alice"
        esim.headline() shouldBe "rsp.example.com"
        PayloadParser.parse("otpauth-migration://offline?data=abc").headline().shouldBeNull()
        PayloadParser.parse("otpauth://totp/alice?secret=$SECRET").headline() shouldBe "alice"
        for (open in listOf("hello", "https://example.com", "WIFI:S:n;T:WPA;P:password;;", "tel:123")) {
            withClue(open) { PayloadParser.parse(open).isSecret shouldBe false }
        }
    }

    /** What a code says apart from its secret, for looking through the Library. */
    @Test
    fun textWithoutSecret_leavesTheRestToBeFound() {
        fun open(text: String) = PayloadParser.parse(text).textWithoutSecret(text)
        open("otpauth://totp/Example:alice?secret=$SECRET&issuer=Example").let {
            it shouldNotContain SECRET
            it shouldBe "Example alice"
        }
        open("LPA:1\$rsp.example.com\$JQ-209U6H") shouldBe "rsp.example.com"
        open("WIFI:S:home;T:WPA;P:hunter22;;").let {
            it shouldNotContain "hunter22"
            it shouldBe "WIFI:S:home;T:WPA"
        }
        open("just words") shouldBe "just words"
        PayloadParser.parse("otpauth-migration://offline?data=abc").shouldBeInstanceOf<Payload.LoginKey>()
        open("otpauth-migration://offline?data=abc") shouldBe ""
    }

    private companion object {
        const val SECRET = "JBSWY3DPEHPK3PXP"
    }
}
