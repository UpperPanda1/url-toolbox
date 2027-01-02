package io.github.upperpanda1.urltoolbox.feature.scanner

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.ScanOutcome
import io.github.upperpanda1.urltoolbox.core.data.ScannedCode
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.feature.scanner.camera.CameraControls
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class ScanScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val events = mutableListOf<ScanEvent>()

    @Before
    fun setUp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    private fun show(
        state: ScanUiState = ScanUiState(),
        view: ScanView = ScanView.Camera,
    ) = show(view) { state }

    private fun show(
        view: ScanView = ScanView.Camera,
        state: () -> ScanUiState,
    ) = compose.setContent {
        UrlToolboxTheme(dynamicColor = false) {
            ScanScreen(
                state = state(),
                view = view,
                actions =
                    ScanActions(
                        allowCamera = { calls += "allow" },
                        openSettings = { calls += "settings" },
                        retryCamera = { calls += "retry" },
                        pickPicture = { calls += "picture" },
                        openAppSettings = { calls += "android settings" },
                    ),
                navigation =
                    ResultNavigation(
                        { true },
                        {},
                        { calls += "check ${it.text} ${it.trace} ${it.oneLink}" },
                        { calls += "code $it" },
                    ),
                onEvent = { events += it },
                organise = { Text("organise item $it") },
            ) { Text("the camera runs") }
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun result(text: String): ScanSheet.Result {
        val engine = UrlEngineFactory.create()
        val reading = CodeReading(PayloadParser.parse(text), engine.inspectAll(text).firstOrNull())
        return ScanSheet.Result(ScannedCode(text, BarcodeFormat.QR_CODE, ItemSource.CAMERA), ScanOutcome(reading, null))
    }

    @Test
    fun firstVisit_explains_andAsksOnlyWhenTapped() {
        show(view = ScanView.Ask)

        compose.onNodeWithText("What the camera sees stays on your phone.").assertIsDisplayed()
        compose.onNodeWithText("the camera runs").assertDoesNotExist()
        calls shouldBe emptyList()
        tap("Allow camera")
        calls shouldBe listOf("allow")
    }

    /** Every state without a camera still scans pictures. */
    @Test
    fun withoutTheCamera_aPictureAlwaysWorks_off() {
        show(view = ScanView.Off)

        compose.onNodeWithText("The camera is off for URL Toolbox").assertIsDisplayed()
        tap("Scan a picture")
        tap("Open settings")
        compose.onNodeWithText("Allow camera").assertDoesNotExist()
        calls shouldBe listOf("picture", "android settings")
    }

    @Test
    fun withoutTheCamera_aPictureAlwaysWorks_missing() {
        show(view = ScanView.Missing)

        compose.onNodeWithText("This device has no camera").assertIsDisplayed()
        tap("Scan a picture")
        compose.onNodeWithText("Open settings").assertDoesNotExist()
        calls shouldBe listOf("picture")
    }

    @Test
    fun aBusyCamera_canBeTriedAgain() {
        show(view = ScanView.Unavailable)

        tap("Try again")
        calls shouldBe listOf("retry")
    }

    @Test
    fun theCamera_runsOnlyWhileNoResultShows() {
        show(ScanUiState(sheet = result("hello")))

        compose.onNodeWithText("the camera runs").assertDoesNotExist()
        compose.onNodeWithText("hello").assertIsDisplayed()
    }

    @Test
    fun theCamera_keepsRunningWhileTheFrameSnapsShut() {
        show(ScanUiState(found = true))

        compose.onNodeWithText("the camera runs").assertIsDisplayed()
    }

    /** Trace names the server it will contact, and hands the whole text to Check. */
    @Test
    fun aShortLink_handsItsTraceToCheck() {
        show(ScanUiState(sheet = result("https://bit.ly/3xYz")))

        compose.onNodeWithText("Can't tell yet").assertIsDisplayed()
        tap("Trace redirects")
        tap("See in Check")
        calls shouldBe listOf("check https://bit.ly/3xYz true true", "check https://bit.ly/3xYz false true")
        events shouldBe listOf(ScanEvent.SheetClosed, ScanEvent.SheetClosed)
    }

    @Test
    fun aRouterLink_offersNoTrace() {
        show(ScanUiState(sheet = result("http://192.168.1.1/")))

        compose.onNodeWithText("Careful").assertIsDisplayed()
        compose.onNodeWithText("Trace redirects", substring = true).assertDoesNotExist()
    }

    @Test
    fun unsavedResult_canBeSaved() {
        show(ScanUiState(sheet = result("hello")))

        compose.onNodeWithText("Not saved").assertIsDisplayed()
        tap("Save")
        events shouldBe listOf(ScanEvent.Save)
    }

    /** What isn't saved has nothing to put a label on. */
    @Test
    fun onlyASavedResult_canBeOrganised() {
        var state by mutableStateOf(ScanUiState(sheet = result("hello")))
        show { state }
        compose.onNodeWithText("organise item", substring = true).assertDoesNotExist()

        val scan = NewScan("hello", ContentType.TEXT, null, ItemSource.CAMERA, null, null)
        val saved = runBlocking { FakeLibrary().save(scan) }
        val result = result("hello")
        state = ScanUiState(sheet = result.copy(outcome = result.outcome.copy(saved = saved)))
        compose.onNodeWithText("organise item ${saved.id}").assertExists()
    }

    @Test
    fun wifiPassword_isHiddenUntilAskedFor() {
        show(ScanUiState(sheet = result("WIFI:S:Cafe;T:WPA;P:secret-word;;")))

        compose.onNodeWithText("secret-word").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show Password").performClick()
        compose.onNodeWithText("secret-word").assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide Password").performClick()
        compose.onNodeWithText("secret-word").assertDoesNotExist()
    }

    @Test
    fun aSecret_saysWhyItWasntSaved_andCanBe() {
        show(ScanUiState(sheet = result("otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP")))
        compose
            .onNodeWithText("Not saved: whoever has it can make your login codes")
            .performScrollTo()
            .assertIsDisplayed()
        tap("Save")
        events.last() shouldBe ScanEvent.Save
    }

    @Test
    fun anEsim_saysWhyItWasntSaved() {
        show(ScanUiState(sheet = result("LPA:1\$rsp.example.com\$JQ-1")))
        compose.onNodeWithText("Not saved: whoever has it can take your eSIM").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun severalCodes_arePickedFromAList() {
        val codes =
            listOf("https://example.org/a", "WIFI:S:Cafe;T:WPA;P:secret-word;;").map {
                PictureCode(ScannedCode(it, BarcodeFormat.QR_CODE, ItemSource.IMAGE), PayloadParser.parse(it))
            }
        show(ScanUiState(sheet = ScanSheet.Choice(codes)))

        compose.onNodeWithText("2 codes in this picture").assertIsDisplayed()
        compose.onNodeWithText("example.org").assertIsDisplayed()
        tap("Cafe")
        events shouldBe listOf(ScanEvent.CodePicked(codes[1]))
    }

    @Test
    fun aMessage_isShown_andThenOver() {
        compose.mainClock.autoAdvance = false
        show(ScanUiState(message = ScanMessage.NoCodeInPicture))

        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("No code found in that picture.").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(10_000)
        events shouldBe listOf(ScanEvent.MessageShown)
    }

    @Test
    fun cameraView_sameCodeInView_saysSo() {
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                CameraView(CameraControls(), sameCodeInView = true, { 0f }, onPickPicture = {}) { _, _ -> }
            }
        }

        compose.onNodeWithText("Already scanned. Point away to scan it again.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Light").assertDoesNotExist()
    }

    @Test
    fun scanView_followsPermissionThenFailure() {
        scanView(CameraAccess.Ready, failed = false) shouldBe ScanView.Camera
        scanView(CameraAccess.Ready, failed = true) shouldBe ScanView.Unavailable
        // A lost permission explains more than the failure it causes.
        scanView(CameraAccess.Ask, failed = true) shouldBe ScanView.Ask
        scanView(CameraAccess.Off, failed = true) shouldBe ScanView.Off
        scanView(CameraAccess.Missing, failed = false) shouldBe ScanView.Missing
    }

    @Test
    fun asZoom_hasOneDigitAtMost() {
        1f.asZoom() shouldBe "1"
        2f.asZoom() shouldBe "2"
        1.44f.asZoom() shouldBe "1.4"
        1.96f.asZoom() shouldBe "2"
    }
}
