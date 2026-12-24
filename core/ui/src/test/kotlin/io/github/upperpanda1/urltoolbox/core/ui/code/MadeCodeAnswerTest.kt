package io.github.upperpanda1.urltoolbox.core.ui.code

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.ui.picture.forgetSharedFolders
import io.github.upperpanda1.urltoolbox.core.ui.picture.rememberPictureActions
import io.github.upperpanda1.urltoolbox.core.ui.picture.scannedText
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class MadeCodeAnswerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Android's window for choosing a place: notes the names it was asked for, and answers when told to. */
    private inner class Places :
        ActivityResultRegistry(),
        ActivityResultRegistryOwner {
        val asked = mutableListOf<Any?>()
        private var request = 0

        override val activityResultRegistry get() = this

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            asked += input
            request = requestCode
        }

        fun choose(place: Uri?) {
            compose.runOnUiThread { dispatchResult(request, place) }
        }
    }

    private val places = Places()

    @Before
    fun setUp() = forgetSharedFolders()

    @Composable
    private fun Answer(
        text: String,
        look: QrLook = QrLook.CANDY,
    ) = CompositionLocalProvider(LocalActivityResultRegistryOwner provides places) {
        UrlToolboxTheme(dynamicColor = false) {
            val snackbar = remember { SnackbarHostState() }
            Column {
                val code = remember { requireNotNull(QrEncoder.encode(text)) }
                val made = remember { MadeCode(text, code, PayloadParser.parse(text), null) }
                MadeCodeAnswer(made, look, rememberPictureActions(snackbar), captioned = true)
                SnackbarHost(snackbar)
            }
        }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun share_opensTheShareSheet_withAPictureThatScans() {
        compose.setContent { Answer(WIFI) }

        compose.onNodeWithText("Share").performClick()

        var chooser: Intent? = null
        compose.waitUntil(5_000) {
            chooser = shadowOf(compose.activity).nextStartedActivity ?: chooser
            chooser != null
        }
        val send = IntentCompat.getParcelableExtra(chooser!!, Intent.EXTRA_INTENT, Intent::class.java).shouldNotBeNull()
        send.getStringExtra(Intent.EXTRA_TITLE) shouldBe "Wi-Fi \u00B7 Cafe Pixel"
        val picture = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java).shouldNotBeNull()
        val bitmap =
            context.contentResolver.openInputStream(picture).use { android.graphics.BitmapFactory.decodeStream(it) }
        bitmap.scannedText() shouldBe WIFI
        (bitmap.width >= 1024) shouldBe true
    }

    @Test
    fun savePicture_asksWhere_andWritesIt_evenIfAndroidEndedTheAppMeanwhile() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Answer(WIFI) }
        val file = File(context.cacheDir, "chosen.png").apply { createNewFile() }

        compose.onNodeWithText("Save picture").performClick()
        places.asked shouldBe listOf("qr-code.png")
        restoration.emulateSavedInstanceStateRestore()
        places.choose(Uri.fromFile(file))

        waitFor("Picture saved.")
        android.graphics.BitmapFactory
            .decodeFile(file.path)
            .scannedText() shouldBe WIFI
    }

    @Test
    fun savePicture_whereNothingCanBeWritten_saysSo() {
        compose.setContent { Answer(WIFI) }

        compose.onNodeWithText("Save picture").performClick()
        places.choose(Uri.fromFile(File("/nowhere/a.png")))

        waitFor("The picture couldn't be saved.")
    }

    @Test
    fun savePicture_closingTheWindow_saysNothing() {
        compose.setContent { Answer(WIFI) }

        compose.onNodeWithText("Save picture").performClick()
        places.choose(null)
        compose.waitForIdle()

        compose.onAllNodesWithText("Picture", substring = true).fetchSemanticsNodes().size shouldBe 0
    }

    @Test
    fun aTapOnTheCode_showsItFullScreen_bright_andCloseEndsIt() {
        compose.setContent { Answer(WIFI) }

        compose.onNodeWithTag("code_square").performClick()

        compose.onNodeWithTag("code_full_screen").assertIsDisplayed()
        val dialog = ShadowDialog.getLatestDialog().shouldNotBeNull()
        dialog.window!!.attributes.screenBrightness shouldBe WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        // Only that window: the reader's own brightness is back as soon as it closes.
        compose.activity.window.attributes.screenBrightness shouldBe
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE

        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithTag("code_full_screen").assertDoesNotExist()
    }

    /** Turned sideways there is no room below the code, so the way out stands beside it. */
    @Test
    @Config(qualifiers = "w800dp-h411dp-xhdpi")
    fun fullScreen_landscape_hasCloseInSight() {
        compose.setContent { Answer(WIFI) }
        compose.onNodeWithText("Full screen").performSemanticsAction(SemanticsActions.OnClick)

        compose.onNodeWithText("Close").assertIsDisplayed()
    }

    /** An unfolded phone, or half a screen: hardly wider than high, with no room beside the code. */
    @Test
    @Config(qualifiers = "w600dp-h560dp-xhdpi")
    fun fullScreen_almostSquare_hasCloseInSight() {
        compose.setContent { Answer(WIFI) }
        compose.onNodeWithText("Full screen").performSemanticsAction(SemanticsActions.OnClick)

        compose.onNodeWithText("Close").assertIsDisplayed().assertWidthIsAtLeast(64.dp)
    }

    /** The window is white, so what Android draws on it is dark, at the top and at the bottom. */
    @Test
    fun fullScreen_hasDarkIconsInBothBars() {
        compose.setContent { Answer(WIFI) }
        compose.onNodeWithText("Full screen").performClick()
        compose.waitForIdle()

        val window = ShadowDialog.getLatestDialog().window!!
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars shouldBe true
        bars.isAppearanceLightNavigationBars shouldBe true
    }

    /** The message about the first try stays for seconds; a second tap meanwhile must do something. */
    @Test
    fun share_afterItFailed_canBeTriedAgainAtOnce() {
        val inTheWay = File(context.cacheDir, "shared").apply { writeText("not a folder") }
        compose.setContent { Answer(WIFI) }
        compose.onNodeWithText("Share").performClick()
        waitFor("The picture couldn't be shared. The phone may be full.")

        inTheWay.delete()
        compose.onNodeWithText("Share").performClick()

        compose.waitUntil(2_000) { shadowOf(compose.activity).nextStartedActivity != null }
    }

    @Test
    fun fullScreen_backClosesIt() {
        compose.setContent { Answer(WIFI) }
        compose.onNodeWithText("Full screen").performClick()
        compose.waitForIdle()

        compose.runOnUiThread { (ShadowDialog.getLatestDialog() as Dialog).onBackPressed() }

        compose.waitForIdle()
        compose.onNodeWithTag("code_full_screen").assertDoesNotExist()
    }

    /** A phone put down with a code on it doesn't stay lit for ever. */
    @Test
    fun fullScreen_keepsTheScreenOn_forTwoMinutes() {
        compose.setContent { Answer(WIFI) }
        compose.onNodeWithText("Full screen").performClick()
        compose.waitForIdle()

        fun keptOn() =
            ShadowDialog
                .getLatestDialog()
                .window!!
                .decorView
                .anyKeepsScreenOn()
        keptOn() shouldBe true
        compose.mainClock.advanceTimeBy(115_000)
        compose.waitForIdle()
        keptOn() shouldBe true
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        keptOn() shouldBe false
    }

    private fun android.view.View.anyKeepsScreenOn(): Boolean =
        keepScreenOn ||
            (this as? android.view.ViewGroup)?.let { g ->
                (0 until g.childCount).any { g.getChildAt(it).anyKeepsScreenOn() }
            } ==
            true

    /** One picture with a name, big enough to tap; the password is nowhere, on screen or read aloud. */
    @Test
    fun theCode_isOnePictureToTalkBack_withoutThePassword() {
        compose.setContent { Answer(WIFI) }

        compose
            .onNodeWithContentDescription("QR code: Wi-Fi \u00B7 Cafe Pixel")
            .assertWidthIsEqualTo(232.dp)
            .assertHeightIsEqualTo(232.dp)
            .fetchSemanticsNode()
            .config[SemanticsActions.OnClick]
            .label shouldBe "Full screen"
        compose.onNodeWithText("Wi-Fi \u00B7 Cafe Pixel").assertIsDisplayed()
        everythingSaid().filter { "lemon" in it }.shouldBeEmpty()
        compose.onNodeWithText("Full screen").performClick()
        compose.onNodeWithTag("code_full_screen").assertIsDisplayed()
        everythingSaid().filter { "lemon" in it }.shouldBeEmpty()
    }

    private fun everythingSaid(): List<String> =
        compose
            .onAllNodes(
                androidx.compose.ui.test
                    .SemanticsMatcher("any") { true },
            ).fetchSemanticsNodes()
            .flatMap { node ->
                val texts =
                    node.config
                        .getOrElseNullable(SemanticsProperties.Text) { null }
                        .orEmpty()
                        .map { it.text }
                texts + node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()
            }

    private companion object {
        const val WIFI = "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;"
    }
}
