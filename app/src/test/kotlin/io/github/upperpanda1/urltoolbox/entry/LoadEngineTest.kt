package io.github.upperpanda1.urltoolbox.entry

import dagger.Lazy
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import okhttp3.OkHttp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class LoadEngineTest {
    /** On the main thread it would freeze the first screen it is meant to hurry. */
    @Test
    fun engine_isBuiltByTheDispatcherItWasGiven_notByTheCaller() {
        OkHttp.initialize(RuntimeEnvironment.getApplication())
        val background = StandardTestDispatcher()
        var built = 0
        val engine =
            Lazy {
                built++
                UrlEngineFactory.create()
            }

        CoroutineScope(Dispatchers.Unconfined).launch { LoadEngine(engine, background)() }
        built shouldBe 0

        background.scheduler.runCurrent()
        built shouldBe 1
    }
}
