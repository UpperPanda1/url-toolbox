package io.github.upperpanda1.urltoolbox.core.url

import io.kotest.matchers.longs.shouldBeLessThan
import org.junit.Test
import kotlin.system.measureNanoTime

/**
 * Speed budgets (M1a plan, Task 8). JVM numbers on the build machine, so they guard against
 * regressions; phone timings are on the phone-test list.
 */
class PerformanceTest {
    @Test
    fun performance_engineInit_under300ms() {
        val nanos = measureNanoTime { UrlEngineFactory.create().inspectOffline("https://paypal.com/") }

        (nanos / NANOS_PER_MILLI) shouldBeLessThan 300L
    }

    @Test
    fun performance_typicalUrl_under10ms() {
        val inspector = UrlEngineFactory.create()
        val url =
            "https://www.amazon.com/dp/B000123456/ref=sr_1_1" +
                "?keywords=headphones&utm_source=newsletter&utm_medium=email"
        repeat(WARM_UP) { inspector.inspectOffline(url) }

        val samples = List(SAMPLES) { measureNanoTime { inspector.inspectOffline(url) } }.sorted()
        val median = samples[SAMPLES / 2]

        (median / NANOS_PER_MILLI) shouldBeLessThan 10L
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
        const val WARM_UP = 50
        const val SAMPLES = 200
    }
}
