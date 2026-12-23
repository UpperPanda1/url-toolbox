package io.github.upperpanda1.urltoolbox.core.network.shorten

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.Test

class ServiceApiTest {
    /** An answer nested tens of thousands deep must not use up the stack, which is small on a phone. */
    @Test
    fun jsonObject_deeplyNested_worksOnASmallStack() {
        for (open in listOf("[", """{"a":""", """[{"a":""", """{"a":[""")) {
            var problem: Throwable? = null
            val worker =
                Thread(null, {
                    problem =
                        runCatching { jsonObject(open.repeat(65_000 / open.length)).shouldBeNull() }.exceptionOrNull()
                }, "small", 256 * 1024L)
            worker.start()
            worker.join()
            withClue(open) { problem.shouldBeNull() }
        }
    }
}
