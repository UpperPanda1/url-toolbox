package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.screenshots.recordScreen
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class LibraryScreenshotTest {
    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private val now = Instant.parse("2026-12-23T15:00:00Z")

    private val items =
        listOf(
            item(
                "http://shop.example.com/menu",
                ContentType.URL,
                now.minusSeconds(1_700),
                "http://shop.example.com/menu",
            ).copy(scanCount = 3, verdict = Verdict.CAUTION),
            madeCode("WIFI:S:Cafe Pixel;T:WPA;P:secret-word;;", ContentType.WIFI, now.minusSeconds(2_000)),
            madeCode("https://www.example.org/lemon", ContentType.URL, now.minusSeconds(2_100)),
            shortLink(at = now.minusSeconds(2_400)),
            item("WIFI:S:Cafe Pixel;T:WPA;P:secret-word;;", ContentType.WIFI, now.minusSeconds(3_300)),
            item("https://example.org/a", ContentType.URL, now.minusSeconds(4_000), "https://example.org/a"),
            item("MECARD:N:Lovelace,Ada;TEL:123;;", ContentType.CONTACT, now.minusSeconds(80_000)),
            item("4006381333931", ContentType.PRODUCT, now.minusSeconds(90_000)).copy(format = BarcodeFormat.EAN_13),
            item("Table 12, order at the bar", ContentType.TEXT, now.minusSeconds(2_000_000)),
        )

    @Composable
    private fun Screen(
        items: List<SavedItem>,
        dark: Boolean,
    ) = UrlToolboxTheme(darkTheme = dark, dynamicColor = false) {
        LibraryScreen(
            LibraryUiState(
                ready = true,
                nothingYet = items.isEmpty(),
                days =
                    historyDays(
                        items,
                        now,
                        ZoneOffset.UTC,
                    ),
                kinds =
                    items
                        .map {
                            it.kind
                        }.toSet(),
            ),
            {},
            {},
            {},
            ResultNavigation({ true }, {}, {}, {}),
        )
    }

    /** One of each kind that M7d added. The login key was saved as a text by an older app; no row has a secret. */
    private val newerKinds =
        listOf(
            "otpauth://totp/Example:alice@example.com?secret=JBSWY3DPEHPK3PXP" to ContentType.TEXT,
            "otpauth-migration://offline?data=CjEKCkhlbGxv" to ContentType.LOGIN_KEY,
            "LPA:1\$rsp.example.com\$JQ-209U6H-6I82J5" to ContentType.ESIM,
            "BCD\n002\n1\nSCT\n\nFranz Mustermann\nDE71110220330123456789\nEUR12.30" to ContentType.PAYMENT,
            "M1DESMARAIS/LUC       EABC123 YULFRAAC 0834 326J001A0025 100" to ContentType.BOARDING_PASS,
            "(01)09506000134352(17)271231(10)ABC123" to ContentType.PRODUCT,
            "tel:*21*15551234567%23" to ContentType.PHONE,
        ).mapIndexed { i, (text, type) -> item(text, type, now.minusSeconds(600L * i)) }

    @Test
    fun newerKinds_light() =
        recordScreen("src/test/screenshots/library_newerKinds_light.png") { Screen(newerKinds, dark = false) }

    @Test
    fun newerKinds_dark() =
        recordScreen("src/test/screenshots/library_newerKinds_dark.png") { Screen(newerKinds, dark = true) }

    /** Every colour, one of them on a link that needs care, and a colour without a name. */
    private val labelled =
        listOf("Lunch menu", "Office Wi-Fi", "Demo code", "My notes, short", "Home", null)
            .zip(LabelColor.entries + LabelColor.PINK)
            .mapIndexed { index, (name, color) -> items[index].copy(title = name, labelColor = color) }

    private fun captureLabels(
        name: String,
        dark: Boolean,
    ) = recordScreen("src/test/screenshots/library_$name.png") { Screen(labelled, dark) }

    @Test
    fun labels_light() = captureLabels("labels_light", dark = false)

    @Test
    fun labels_dark() = captureLabels("labels_dark", dark = true)

    private fun capture(
        name: String,
        full: Boolean,
        dark: Boolean,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) = recordScreen("src/test/screenshots/library_$name.png", options = options) {
        Screen(if (full) items else emptyList(), dark)
    }

    @Test
    fun full_light() = capture("full_light", full = true, dark = false)

    @Test
    fun full_dark() = capture("full_dark", full = true, dark = true)

    @Test
    fun empty_light() = capture("empty_light", full = false, dark = false)

    @Test
    fun empty_dark() = capture("empty_dark", full = false, dark = true)

    @Test
    fun full_fontScale2() =
        capture("full_fontScale2", true, false, RoborazziComposeOptions.Builder().fontScale(2f).build())

    @Test
    @Config(qualifiers = "w840dp-h700dp-xhdpi")
    fun full_tablet() = capture("full_tablet", full = true, dark = false)
}
