package io.github.upperpanda1.urltoolbox.feature.scanner

import android.Manifest
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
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

    @Test
    fun secondNo_leadsToSettings_notToAButtonThatDoesNothing() {
        mayExplain(false)
        lateinit var permission: CameraPermission
        compose.setContent {
            val owner =
                object : ActivityResultRegistryOwner {
                    override val activityResultRegistry = android
                }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                permission = rememberCameraPermission()
            }
        }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Ask }

        compose.runOnIdle { permission.ask() }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Ask }

        asksAgain = false
        compose.runOnIdle { permission.ask() }
        compose.runOnIdle { permission.access shouldBe CameraAccess.Off }
    }
}
