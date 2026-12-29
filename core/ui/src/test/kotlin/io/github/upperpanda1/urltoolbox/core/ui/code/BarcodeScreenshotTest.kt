package io.github.upperpanda1.urltoolbox.core.ui.code

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.BarcodeEncoder
import io.github.upperpanda1.urltoolbox.core.screenshots.recordScreen
import io.github.upperpanda1.urltoolbox.core.testing.scannedBarcode
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** A scanned barcode shown again. Every picture is read: one that looks right and can't be read is worthless. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class BarcodeScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(
        text: String,
        format: BarcodeFormat,
        dark: Boolean = false,
    ) = compose.setContent {
        UrlToolboxTheme(darkTheme = dark, dynamicColor = false) {
            val code = requireNotNull(BarcodeEncoder.encode(text, format))
            FullScreenBarcode(code, PayloadParser.parse(text, format), registrableDomain = null) {}
        }
    }

    private fun capture(
        name: String,
        text: String,
        format: BarcodeFormat,
        dark: Boolean = false,
    ) {
        show(text, format, dark)
        val picture = File("src/test/screenshots/barcode_$name.png")
        compose.onNodeWithTag("code_full_screen").recordScreen(picture.path)
        compose.onNodeWithText("Close").assertIsDisplayed()
        scannedBarcode(picture) shouldBe (format.name to text)
    }

    @Test
    fun aProduct() = capture("product", "4006381333931", BarcodeFormat.EAN_13)

    @Test
    fun aCard_dark_isWhiteAllTheSame() = capture("card_dark", "Member 0042", BarcodeFormat.CODE_128, dark = true)

    /** Across the screen its bars would be thinner than a dp. */
    @Test
    fun aLongOne_runsAlongTheScreen() = capture("long", "ABCDEFGHIJKLM1234567890-/.NOPQRSTU", BarcodeFormat.CODE_39)

    @Test
    fun aDataMatrix() = capture("dataMatrix", "M7b 2026", BarcodeFormat.DATA_MATRIX)

    @Test
    fun aBoardingPass() =
        capture(
            "boardingPass",
            "M1LOVELACE/ADA        EABC123 DACLHRBG 0201 363Y012A0042 100",
            BarcodeFormat.PDF_417,
        )

    @Test
    @Config(qualifiers = "w800dp-h411dp-xhdpi")
    fun landscape() = capture("landscape", "4006381333931", BarcodeFormat.EAN_13)

    @Test
    fun fontScale2() {
        RuntimeEnvironment.setFontScale(2f)
        capture("fontScale2", "Member 0042", BarcodeFormat.CODE_128)
    }

    /** A small window beside another app: said so, not drawn with its end cut off. */
    @Test
    @Config(qualifiers = "w220dp-h320dp-mdpi")
    fun noRoom_isSaid() {
        show("a".repeat(80), BarcodeFormat.CODE_128)
        compose.onNodeWithText("There isn't enough room here to show this barcode.").assertIsDisplayed()
        compose.onNodeWithText("Close").assertExists()
    }
}
