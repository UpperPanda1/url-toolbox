package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * CameraX on the emulator's made-up camera, which shows a moving pattern and no code. Proves that the camera starts,
 * that frames reach the reader, and that leaving the screen lets go of it; not that a real code is read.
 *
 * Not on the Android 17 image: showing a window there makes the emulator's graphics end the system ("hasReadColorBufferDma",
 * emulator 37.3.10, 2026-12-23), and the test's result is lost with it. The workflow runs Android 8 as well for this.
 */
@SdkSuppress(maxSdkVersion = 36)
@RunWith(AndroidJUnit4::class)
class CameraPaneDeviceTest {
    @get:Rule
    val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val inUse: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Before
    fun watchCameras() {
        val context = compose.activity
        assumeTrue(context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        val watcher =
            object : CameraManager.AvailabilityCallback() {
                override fun onCameraUnavailable(cameraId: String) {
                    inUse += cameraId
                }

                override fun onCameraAvailable(cameraId: String) {
                    inUse -= cameraId
                }
            }
        context.getSystemService(CameraManager::class.java).registerAvailabilityCallback(
            watcher,
            Handler(Looper.getMainLooper()),
        )
    }

    @Test
    fun camera_runsWhileShown_andIsLetGoWhenNot() {
        var shown by mutableStateOf(true)
        val frames = AtomicInteger()
        var failed = false
        val controls = CameraControls()
        compose.setContent {
            if (shown) {
                CameraPane(
                    viewfinder = Viewfinder(400f, 800f, 260f),
                    controls = controls,
                    onResult = { frames.incrementAndGet() },
                    onFailure = { failed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        compose.waitUntil(START_MS) { frames.get() >= 5 || failed }
        assertFalse("the camera failed", failed)
        assertEquals("cameras in use", 1, inUse.size)

        shown = false
        compose.waitUntil(START_MS) { inUse.isEmpty() }
        val after = frames.get()
        Thread.sleep(1_000)
        assertEquals("frames after leaving", after, frames.get())

        // And it starts again, as it does when a result is closed.
        shown = true
        compose.waitUntil(START_MS) { frames.get() >= after + 5 || failed }
        assertFalse("the camera failed the second time", failed)
    }

    private companion object {
        /** Generous: the emulator on a shared runner is slow to open its camera. */
        const val START_MS = 60_000L
    }
}
