package io.github.upperpanda1.urltoolbox.core.data

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.measureTimedValue

/**
 * How long the first check after a start takes on Android, which is why the app loads the engine early (M7a plan, F11).
 * Written to the log and not judged: it says something about the emulator and the test build, not about a phone. Its name
 * puts it before the other tests of the engine, so that nothing is loaded yet.
 */
@RunWith(AndroidJUnit4::class)
class EngineStartDeviceTest {
    @Test
    fun firstCheck_andTheOnesAfterIt() {
        val (engine, building) = measureTimedValue { UrlEngineFactory.create() }
        val (first, checking) = measureTimedValue { engine.inspectUrl("https://www.example.com/?utm_source=x") }
        val (second, again) = measureTimedValue { engine.inspectUrl("https://shop.example.org/a?utm_source=x") }

        Log.i("EngineStart", "built $building, first check $checking, second $again")
        assertEquals(Verdict.LOOKS_OKAY, first.verdict)
        assertEquals("https://shop.example.org/a", second.cleanedUrl)
    }
}
