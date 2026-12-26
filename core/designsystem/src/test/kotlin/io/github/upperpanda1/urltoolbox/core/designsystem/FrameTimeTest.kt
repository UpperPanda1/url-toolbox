package io.github.upperpanda1.urltoolbox.core.designsystem

import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.animation.AnimationUtils
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.longs.shouldBeLessThan
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Guards what keeps screenshots from coming out blank now and then (docs/handoff.md §8, "blank").
 *
 * When a screen asks for its next frame while one is being drawn, as a real screen does, Robolectric puts its made-up
 * clock forward by a frame time at once. The frame in hand is then stamped that much too early. If drawing took less
 * real time than that, the stamp lies before the last frame's, and Android's drawing code leaves the frame out as
 * already drawn. Robolectric makes up for less than 2 ms; AndroidComposeConventionPlugin keeps the frame time below
 * that.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class FrameTimeTest {
    @Test
    fun frame_whileTheNextIsAskedFor_isStampedLessThanTwoMillisecondsEarly() {
        val early = mutableListOf<Long>()
        ActivityScenario.launch(ComponentActivity::class.java).use { window ->
            window.onActivity { activity ->
                val screen = ComposeView(activity)
                screen.setContent {
                    Spacer(
                        Modifier.fillMaxSize().drawBehind {
                            Choreographer.getInstance().postFrameCallback { }
                            early += SystemClock.uptimeMillis() - AnimationUtils.currentAnimationTimeMillis()
                        },
                    )
                }
                activity.setContentView(screen)
                shadowOf(Looper.getMainLooper()).idle()
            }
        }

        early.shouldNotBeEmpty()
        early.max() shouldBeLessThan 2
    }
}
