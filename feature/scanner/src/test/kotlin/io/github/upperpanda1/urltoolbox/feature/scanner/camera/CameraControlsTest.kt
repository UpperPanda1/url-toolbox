package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import io.kotest.matchers.shouldBe
import org.junit.Test

class CameraControlsTest {
    private val calls = mutableListOf<String>()

    private fun camera(
        light: Boolean = true,
        zoom: Float = 8f,
    ) = object : CameraHardware {
        override val hasLight = light
        override val maxZoom = zoom

        override fun setLight(on: Boolean) {
            calls += "light $on"
        }

        override fun setZoom(ratio: Float) {
            calls += "zoom $ratio"
        }
    }

    private val controls = CameraControls()

    @Test
    fun light_goesOnAndOff() {
        controls.started(camera())

        controls.toggleLight()
        controls.lightOn shouldBe true
        controls.toggleLight()
        controls.lightOn shouldBe false
        calls shouldBe listOf("light true", "light false")
    }

    @Test
    fun zoom_goesCloserAndBack_andFromAPinchBackToOne() {
        controls.started(camera())

        controls.toggleZoom()
        controls.toggleZoom()
        controls.pinched(3.2f)
        controls.toggleZoom()

        controls.zoom shouldBe 1f
        calls shouldBe listOf("zoom 2.0", "zoom 1.0", "zoom 1.0")
    }

    /** The camera forgets the light when it stops; a button that still said "on" would be wrong. */
    @Test
    fun aRestartedCamera_startsWithTheLightOffAndNoZoom() {
        controls.started(camera())
        controls.toggleLight()
        controls.toggleZoom()

        controls.stopped()
        controls.hasLight shouldBe false
        controls.started(camera())

        controls.lightOn shouldBe false
        controls.zoom shouldBe 1f
    }

    /** Back from the home screen, CameraX opens the same camera again: only its opening tells us. */
    @Test
    fun theSameCameraOpenedAgain_alsoStartsAfresh() {
        val camera = camera()
        controls.started(camera)
        controls.toggleLight()
        controls.toggleZoom()

        controls.started(camera)

        controls.lightOn shouldBe false
        controls.zoom shouldBe 1f
    }

    @Test
    fun aSimpleCamera_hasNoButtonsForWhatItCantDo() {
        controls.started(camera(light = false, zoom = 1f))

        controls.hasLight shouldBe false
        controls.canZoom shouldBe false
        controls.toggleLight()
        controls.lightOn shouldBe false
        calls shouldBe emptyList()
    }
}
