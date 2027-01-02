package io.github.upperpanda1.urltoolbox.core.ui.result

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.BarcodeEncoder
import io.github.upperpanda1.urltoolbox.core.ui.initOkHttpForTests
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class ResultSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val made = mutableListOf<String>()

    private fun show(
        text: String,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
    ) {
        val payload = PayloadParser.parse(text, format)
        val inspection =
            when (payload) {
                is Payload.Link -> engine.inspectUrl(payload.url)
                is Payload.Text -> engine.inspectAll(payload.text).firstOrNull()
                else -> null
            }
        val navigation = ResultNavigation({ true }, {}, {}, makeCode = { made += it })
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                ResultSheet(
                    text,
                    payload,
                    inspection,
                    BarcodeEncoder.encode(text, format),
                    navigation,
                    onDismiss = {},
                ) {}
            }
        }
    }

    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = initOkHttpForTests()

    /** The card doesn't show the login name; the new code must have it all the same. */
    @Test
    fun makeCode_handsOverTheCodeExactlyAsScanned() {
        val login = "WIFI:T:WPA2-EAP;S:Office;I:ada;P:12345678;E:PEAP;;"
        show(login)

        compose.onNodeWithText("Make QR code").performClick()

        made shouldBe listOf(login)
    }

    @Test
    fun makeCode_ofALink_isTheLinkOnItsCard() {
        show("https://www.example.org/lemon?utm_source=x")

        compose.onNodeWithText("Make QR code").performScrollTo().performClick()

        made shouldBe listOf("https://www.example.org/lemon")
    }

    /** One text, one offer: the link in it has Shorten, not a second "Make QR code". */
    @Test
    fun makeCode_ofATextWithALink_isTheWholeText_andOfferedOnce() {
        show("Order at https://www.example.org/lemon please")

        compose.onNodeWithText("Shorten").assertExists()
        compose.onNodeWithText("Search the web").assertDoesNotExist()
        compose.onNodeWithText("Make QR code").performScrollTo().performClick()

        made shouldBe listOf("Order at https://www.example.org/lemon please")
    }

    /** `tg://…` or `example.org/menu`: a text to the parser, but there is nothing in it beside the link. */
    @Test
    fun aTextThatIsOnlyALink_isShownOnce_asTheLink() {
        show("tg://login?token=AQIDBA ")

        compose.onNodeWithText("Careful").assertIsDisplayed()
        compose.onNodeWithText("Link in this text").assertDoesNotExist()
        compose.onNodeWithText("Text").assertDoesNotExist()
        compose.onNodeWithText("Make QR code").performScrollTo().performClick()
        made shouldBe listOf("tg://login?token=AQIDBA")
    }

    /** A version on a label reads like an address. What was scanned has to stay there to copy. */
    @Test
    fun aTextThatOnlyLooksLikeAnAddress_isStillThereAsWritten() {
        show("1.2.3.4")

        compose.onNodeWithTag("result_card").assert(hasAnyDescendant(hasText("1.2.3.4")))
        compose.onNodeWithText("Link in this text").assertExists()
    }

    /** The text and the link in it each have a Copy. By ear they were the same button twice. */
    @Test
    fun copyAndShare_ofATextWithALink_sayWhichOfTheTwo() {
        show("Order at https://www.example.org/lemon please")

        compose.onNodeWithContentDescription("Copy text").assertTextEquals("Copy")
        compose.onNodeWithContentDescription("Share text").assertTextEquals("Share")
    }

    @Test
    fun copy_ofATextAlone_isJustCopy() {
        show("Order at the bar please")

        compose.onNodeWithText("Copy").assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy text").assertDoesNotExist()
    }

    @Test
    fun showBarcode_ofACard_isTheCodeWithItsNumber_andCloseLeadsBack() {
        show("Member 0042", BarcodeFormat.CODE_128)

        compose.onNodeWithText("Show barcode").performClick()

        compose.onNodeWithContentDescription("Barcode: Member 0042").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithContentDescription("Barcode: Member 0042").assertDoesNotExist()
        compose.onNodeWithText("Show barcode").assertIsDisplayed()
    }

    @Test
    fun showBarcode_ofAProduct_saysWhichNumber() {
        show("4006381333931", BarcodeFormat.EAN_13)

        compose.onNodeWithText("Show barcode").performClick()

        compose.onNodeWithContentDescription("Barcode: Product code \u00B7 4006381333931").assertIsDisplayed()
    }

    @Test
    fun showBarcode_ofATextWithALink_standsOnce_besideTheText() {
        show("See https://www.example.org/lemon", BarcodeFormat.DATA_MATRIX)
        compose.onAllNodesWithText("Show barcode").assertCountEquals(1)
    }

    @Test
    fun showBarcode_ofALink_standsOnce() {
        show("https://www.example.org/lemon", BarcodeFormat.DATA_MATRIX)
        compose.onAllNodesWithText("Show barcode").assertCountEquals(1)
    }

    @Test
    fun showBarcode_isNotOfferedForAQrCode() {
        show("https://www.example.org/lemon")
        compose.onNodeWithText("Show barcode").assertDoesNotExist()
    }

    @Test
    fun showBarcode_isNotOfferedForGs1Fields() {
        show("(01)09521234543213(10)ABC", BarcodeFormat.CODE_128)
        compose.onNodeWithText("Show barcode").assertDoesNotExist()
        // Nor as a QR code: without the mark that tills go by, its text means nothing to them.
        compose.onNodeWithText("Make QR code").assertDoesNotExist()
        compose.onNodeWithText("Product code").assertIsDisplayed()
    }

    @Test
    fun makeCode_isNotOfferedForAProduct() {
        show("4006381333931", BarcodeFormat.EAN_13)

        compose.onNodeWithText("Copy").assertIsDisplayed()
        compose.onNodeWithText("Make QR code").assertDoesNotExist()
    }

    @Test
    fun search_ofAText_startsTheSearchApp() {
        show("Table 12, order at the bar")

        compose.onNodeWithText("Search the web").performClick()

        val started = shadowOf(compose.activity).nextStartedActivity
        started.action shouldBe Intent.ACTION_WEB_SEARCH
        started.getStringExtra(SearchManager.QUERY) shouldBe "Table 12, order at the bar"
    }

    /** Android's Wi-Fi screen closes itself unless it was started for a result, and then nothing would happen. */
    @Test
    fun connect_startsAndroidsScreenForAResult_andSaysWhenItIsSaved() {
        show("WIFI:S:Cafe;T:WPA;P:12345678;;")

        compose.onNodeWithText("Connect").performClick()

        val started = shadowOf(compose.activity).nextStartedActivityForResult
        started.intent.action shouldBe Settings.ACTION_WIFI_ADD_NETWORKS
        (started.requestCode >= 0) shouldBe true
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(started.intent, Activity.RESULT_OK, Intent()) }
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("Network saved.").assertExists() }.isSuccess
        }
    }

    @Test
    fun noAppForIt_isSaidInTheSheet() {
        shadowOf(compose.activity.application).checkActivities(true)
        show("tel:+431234")

        compose.onNodeWithText("Dial").performClick()

        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("No app can do that.").assertExists() }.isSuccess
        }
    }

    /** Turned around by U+202E, the address would read as somebody else's. */
    @Test
    fun address_withHiddenCharacters_showsThem() {
        show("mailto:eno@\u202Eknab.example")

        compose.onNodeWithText("eno@U+202Eknab.example").assertIsDisplayed()
        revealHidden("Ada") shouldBe "Ada"
    }

    @Test
    fun aLoginKey_isHidden_andGoesOnlyToAnAuthenticator() {
        val key = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP"
        show(key)

        compose.onNodeWithText("Login key").assertIsDisplayed()
        compose.onNodeWithText("JBSWY3DPEHPK3PXP", substring = true).assertDoesNotExist()
        for (word in listOf("Search the web", "Make QR code", "Share", "Show barcode")) {
            compose.onNodeWithText(word).assertDoesNotExist()
        }
        compose.onNodeWithText("Open in authenticator").performClick()
        val started = shadowOf(compose.activity).nextStartedActivity
        started.action shouldBe Intent.ACTION_VIEW
        started.dataString shouldBe key

        compose.onNodeWithContentDescription("Show Key").performClick()
        compose.onNodeWithText("JBSWY3DPEHPK3PXP").assertIsDisplayed()
    }

    /** Its text stands under the barcode when it is shown, so it isn't offered, whatever kind of code it came in. */
    @Test
    fun anEsim_isNeverShownAsABarcode_andOpensAndroidsOwnPage() {
        show("LPA:1\$rsp.example.com\$JQ-209U6H", BarcodeFormat.DATA_MATRIX)

        compose.onNodeWithText("Show barcode").assertDoesNotExist()
        compose.onNodeWithText("Search the web").assertDoesNotExist()
        compose.onNodeWithText("eSIM settings").performClick()
        shadowOf(compose.activity).nextStartedActivity.action shouldBe
            "android.telephony.euicc.action.MANAGE_EMBEDDED_SUBSCRIPTIONS"
    }

    @Test
    fun aCodeThatForwardsCalls_warns_andDialsOnlyAnyway() {
        show("tel:*21*15551234567%23")

        compose.onNodeWithText("This would forward your calls").assertIsDisplayed()
        compose
            .onNodeWithText(
                "Dialled, it sends your calls to 15551234567. Scammers use this to get at your login codes.",
            ).assertIsDisplayed()
        compose.onNodeWithText("Dial").assertDoesNotExist()
        compose.onNodeWithText("Make QR code").assertDoesNotExist()
        compose.onNodeWithText("Dial anyway").performClick()
        val started = shadowOf(compose.activity).nextStartedActivity
        started.action shouldBe Intent.ACTION_DIAL
        started.data?.schemeSpecificPart shouldBe "*21*15551234567#"
    }

    @Test
    fun aLinkOnAPackage_hasItsAnswerFirst_andWhatThePackageSaysBelow() {
        show("https://id.gs1.org/01/09506000134352/10/ABC123?17=771231")

        compose.onNodeWithText("Looks okay").assertIsDisplayed()
        compose.onNodeWithText("On the package").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("9506000134352").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ABC123").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aPaymentLink_opensThePaymentApp_andABillDoesnt() {
        val upi = "upi://pay?pa=shop@upi&pn=Corner%20Shop&am=120.00&cu=INR"
        show(upi)

        compose.onNodeWithText("Compare this with your bill", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Search the web").assertDoesNotExist()
        compose.onNodeWithText("Open payment app").performClick()
        shadowOf(compose.activity).nextStartedActivity.dataString shouldBe upi
    }

    @Test
    fun aPaymentThatCantBeRight_isNotPassedOn() {
        show("BCD\n002\n1\nSCT\n\nFranz Mustermann\nDE72110220330123456789\nEUR12.30")

        compose.onNodeWithText("Don't pay with this code").assertIsDisplayed()
        compose.onNodeWithText("The account number in it can't be right.").assertIsDisplayed()
        compose.onNodeWithText("Make QR code").assertDoesNotExist()
        compose.onNodeWithText("Share").assertDoesNotExist()
    }

    @Test
    fun aBoardingPass_canBeShownAtTheGate_andIsNotSearchedFor() {
        show("M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 100", BarcodeFormat.AZTEC)

        compose.onNodeWithText("Boarding pass").assertIsDisplayed()
        compose.onNodeWithText("Show barcode").assertExists()
        compose.onNodeWithText("Search the web").assertDoesNotExist()
        compose.onNodeWithText("Make QR code").assertDoesNotExist()
    }
}
