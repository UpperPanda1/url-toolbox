package io.github.upperpanda1.urltoolbox.feature.scanner

import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Android's permission question as the reader meets it: refused once, and refused for good. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class CameraPermissionTest {
    @get:Rule
    val compose = createComposeRule()

    /** Android's answer: no, and whether it would still ask after that. */
    private var asksAgain = true

    private val android =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                mayExplain(asksAgain)
                dispatchResult(requestCode, false)
            }
        }

    private fun mayExplain(yes: Boolean) =
        shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>().packageManager).run {
            setSystemFeature("android.hardware.camera.any", true)
            setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, yes)
        }

    private lateinit var permission: CameraPermission
    private val screen =
        object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }

    private fun showPermission() {
        mayExplain(false)
        screen.lifecycle.currentState = Lifecycle.State.RESUMED
        compose.setContent {
            val owner =
                object : ActivityResultRegistryOwner {
                    override val activityResultRegistry = android
                }
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides owner,
                LocalLifecycleOwner provides screen,
            ) {
                permission = rememberCameraPermission()
            }
        }
    }

    /** Someone finds the way to Android's settings alone and lets the app ask again. */
    @Test
    fun comingBack_looksAgainAtWhatAndroidAllows() {
        showPermission()
        asksAgain = false
        compose.runOnIdle { permission.ask() }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Off }

        compose.runOnIdle {
            screen.lifecycle.currentState = Lifecycle.State.STARTED
            mayExplain(true)
            screen.lifecycle.currentState = Lifecycle.State.RESUMED
        }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Ask }
    }

    @Test
    fun secondNo_leadsToSettings_notToAButtonThatDoesNothing() {
        showPermission()
        compose.runOnIdle { permission.access shouldBe CameraAccess.Ask }

        compose.runOnIdle { permission.ask() }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Ask }

        asksAgain = false
        compose.runOnIdle { permission.ask() }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Off }
    }

    /** A phone cleared of Google's and Android's own picture apps has nothing to answer the picker. */
    @Test
    fun picker_withNoAppForIt_saysSo_insteadOfStopping() {
        val launcher =
            object : ActivityResultLauncher<PickVisualMediaRequest>() {
                override val contract = PickVisualMedia()

                override fun launch(
                    input: PickVisualMediaRequest,
                    options: ActivityOptionsCompat?,
                ) = throw ActivityNotFoundException()

                override fun unregister() = Unit
            }
        val events = mutableListOf<ScanEvent>()

        launcher.pickPicture { events += it }

        events shouldBe listOf(ScanEvent.NoPictureApp)
    }
}
