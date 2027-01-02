package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.Barcode
import io.github.upperpanda1.urltoolbox.core.qr.BarcodeEncoder
import io.github.upperpanda1.urltoolbox.core.screenshots.recordScreen
import io.github.upperpanda1.urltoolbox.core.testing.scannedText
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.ui.initOkHttpForTests
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale
import java.util.TimeZone

/** The result of each kind of code, without the sheet around it, from real code texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h900dp-xhdpi")
class ResultScreenshotTest {
    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() {
        initOkHttpForTests()
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private val codes =
        mapOf(
            "link" to "http://shop.example.com/menu?utm_source=poster",
            "textWithLink" to "Your parcel is waiting. Pay here: https://paypa1.com/fee",
            "text" to "Table 12, order at the bar",
            "loginCode" to "tg://login?token=AQIDBAUGBwgJCgsMDQ4PEA",
            "wifi" to "WIFI:S:Cafe Pixel;T:WPA;P:secret-word;;",
            "contact" to
                "BEGIN:VCARD\nVERSION:3.0\nN:Lovelace;Ada\nFN:Ada Lovelace\nORG:Analytical Engines\n" +
                "TITLE:Programmer\n" +
                "TEL:+43 1 234567\nTEL:+43 660 1234\nEMAIL:ada@example.com\nURL:https://example.com\nEND:VCARD",
            "email" to "mailto:hello@example.com?cc=boss@example.com&subject=Table%20for%20two&body=Friday%20at%208%3F",
            "phone" to "tel:+431234567",
            "sms" to "smsto:+431234567:Yes, I will come",
            "place" to "geo:48.8584,2.2945?q=Tower",
            "address" to "geo:0,0?q=1600+Amphitheatre+Parkway,+Mountain+View",
            "event" to
                "BEGIN:VEVENT\nSUMMARY:Pixel party\nLOCATION:Cafe Pixel\nDTSTART:20270101T200000Z\n" +
                "DTEND:20270101T230000Z\nEND:VEVENT",
            "loginKey" to "otpauth://totp/Example:alice@example.com?secret=JBSWY3DPEHPK3PXP",
            "severalLoginKeys" to "otpauth-migration://offline?data=CjEKCkhlbGxvId6tvu8SGEV4",
            "esim" to "LPA:1\$rsp.example.com\$JQ-209U6H-6I82J5",
            "payment" to
                "BCD\n002\n1\nSCT\n\nFranz Mustermann\nDE71110220330123456789\nEUR12.30\n\n\nInvoice 2026-114",
            "paymentWrong" to
                "BCD\n002\n1\nSCT\n\nFranz Mustermann\nDE72110220330123456789\nEUR12.30\n\n\nInvoice 2026-114",
            "paymentLink" to "upi://pay?pa=shop@upi&pn=Corner%20Shop&am=120.00&cu=INR",
            "serviceCode" to "tel:*%2306%23",
            "forwardsCalls" to "tel:*21*15551234567%23",
            "packageLink" to "https://id.gs1.org/01/09506000134352/10/ABC123?17=771231",
        )

    private val pack = PayloadParser.parse("(01)09506000134352(17)771231(15)771130(10)ABC123", BarcodeFormat.DATA_MATRIX)
    private val packTooOld = PayloadParser.parse("(01)09506000134352(17)200131", BarcodeFormat.DATA_MATRIX)

    /** The 32nd day is 1 February in every year, so the picture never changes. */
    private val pass =
        PayloadParser.parse("M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 032J001A0025 100", BarcodeFormat.AZTEC)
    private val passCode = BarcodeEncoder.encode("M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 032J001A0025 100", BarcodeFormat.AZTEC)

    private fun capture(
        name: String,
        payload: Payload,
        dark: Boolean,
        barcode: Barcode? = null,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) {
        val inspection =
            when (payload) {
                is Payload.Link -> engine.inspectUrl(payload.url)
                is Payload.Text -> engine.inspectAll(payload.text).firstOrNull()
                else -> null
            }
        recordScreen("src/test/screenshots/result_$name.png", options = options) {
            UrlToolboxTheme(darkTheme = dark, dynamicColor = false) {
                Surface { Content(payload) { ResultContent("", payload, inspection, barcode, noActions, footer = it) } }
            }
        }
    }

    @Composable
    private fun Content(
        payload: Payload,
        content: @Composable (footer: @Composable () -> Unit) -> Unit,
    ) = content { ResultFooter(if (payload is Payload.Link) "Scanned before \u00B7 3\u00D7" else "Saved to Library") }

    private val noActions = ResultActions(LinkActions({}, {}, {}), {}, {}, {}, {})

    private fun payload(name: String) = PayloadParser.parse(codes.getValue(name))

    private val product = PayloadParser.parse("4006381333931", BarcodeFormat.EAN_13)

    /** As the card of a library or a gym has it. */
    private val card = PayloadParser.parse("Member 0042", BarcodeFormat.CODE_128)

    private val misread = PayloadParser.parse("4006381333932", BarcodeFormat.EAN_13)

    @Test
    fun everyKind_light() {
        codes.keys.forEach { capture("${it}_light", payload(it), dark = false) }
        capture("product_light", misread, dark = false)
        val bars = BarcodeEncoder.encode("4006381333931", BarcodeFormat.EAN_13)
        capture("productRight_light", product, dark = false, bars)
        capture("card_light", card, dark = false, BarcodeEncoder.encode("Member 0042", BarcodeFormat.CODE_128))
        capture("package_light", pack, dark = false)
        capture("packageTooOld_light", packTooOld, dark = false)
        capture("boardingPass_light", pass, dark = false, passCode)
    }

    @Test
    fun everyKind_dark() {
        codes.keys.forEach { capture("${it}_dark", payload(it), dark = true) }
        capture("product_dark", misread, dark = true)
        val bars = BarcodeEncoder.encode("4006381333931", BarcodeFormat.EAN_13)
        capture("productRight_dark", product, dark = true, bars)
        capture("card_dark", card, dark = true, BarcodeEncoder.encode("Member 0042", BarcodeFormat.CODE_128))
        capture("package_dark", pack, dark = true)
        capture("packageTooOld_dark", packTooOld, dark = true)
        capture("boardingPass_dark", pass, dark = true, passCode)
    }

    /** A short link from the Library, as its sheet shows it, to a harmless place and to a worrying one. */
    @Test
    fun shortLink() {
        for (dark in listOf(false, true)) {
            val goesTo = if (dark) "https://paypa1.com/login" else "https://www.example.org/spring-recipes/lemon"
            val name = "result_shortLink_${if (dark) "dark" else "light"}"
            recordScreen("src/test/screenshots/$name.png") {
                UrlToolboxTheme(darkTheme = dark, dynamicColor = false) {
                    Surface {
                        SheetColumn {
                            ShortLinkAnswer(
                                "https://spoo.me/x7Kq2a",
                                goesTo,
                                engine.inspectUrl(goesTo),
                                LinkActions({}, {}, {}),
                                makeCode = {},
                            )
                            ResultFooter("Made Dec 23, 2026, 3:20 PM")
                        }
                    }
                }
            }
        }
    }

    /** A link that was kept after VirusTotal had warned of it; the offline check has nothing against it. */
    @Test
    fun keptLinkWithAWarning() {
        val link = "https://www.example.org/spring-recipes/lemon"
        for (dark in listOf(false, true)) {
            recordScreen("src/test/screenshots/result_keptWarning_${if (dark) "dark" else "light"}.png") {
                UrlToolboxTheme(darkTheme = dark, dynamicColor = false) {
                    Surface {
                        ResultContent(
                            link,
                            Payload.Link(link),
                            engine.inspectUrl(link),
                            barcode = null,
                            noActions,
                            before = SeenBefore(if (dark) Verdict.DANGER else Verdict.CAUTION),
                        ) {
                            ResultFooter("Saved Dec 29, 2026, 3:20 PM") { TextButton(onClick = {}) { Text("Delete") } }
                        }
                    }
                }
            }
        }
    }

    /** A code the person made, as its sheet in the Library shows it: harmless, and a link to a worrying place. */
    @Test
    fun madeCode() {
        for (dark in listOf(false, true)) {
            val text = if (dark) codes.getValue("wifi") else "http://shop.example.com/menu"
            val payload = PayloadParser.parse(text)
            val inspection = (payload as? Payload.Link)?.let { engine.inspectUrl(it.url) }
            val made = requireNotNull(MadeCode.of(text, payload, inspection))
            val picture = File("src/test/screenshots/result_madeCode_${if (dark) "dark" else "light"}.png")
            recordScreen(picture.path) {
                UrlToolboxTheme(darkTheme = dark, dynamicColor = dark) {
                    Surface {
                        SheetColumn {
                            MadeCodeContent(
                                made,
                                QrLook.CANDY,
                                inspection,
                                PictureActions({ _, _, _ -> }, { _, _ -> }),
                            )
                            ResultFooter("Made Dec 24, 2026, 3:31 PM") {
                                TextButton(onClick = {}) { Text("Delete") }
                            }
                        }
                    }
                }
            }
            scannedText(picture) shouldBe text
        }
    }

    /** The longest lines there are: an account number beside its label, and two keys with long names. */
    @Test
    @Config(qualifiers = "w360dp-h1600dp-xhdpi")
    fun small_andFontScale2() {
        for (name in listOf("payment", "loginKey", "forwardsCalls")) {
            capture("${name}_small", payload(name), dark = false)
            val big = RoborazziComposeOptions.Builder().fontScale(2f).build()
            capture("${name}_fontScale2", payload(name), dark = false, options = big)
        }
    }

    @Test
    fun wifi_fontScale2() =
        capture(
            "wifi_fontScale2",
            payload("wifi"),
            dark = false,
            options = RoborazziComposeOptions.Builder().fontScale(2f).build(),
        )
}
