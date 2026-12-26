package io.github.upperpanda1.urltoolbox.core.network

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class JsonTest {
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

    /** The same without depending on the stack, whose limit changes from run to run. */
    @Test
    fun jsonObject_nestedDeeperThanAnyAnswer_isNoAnswer() {
        fun answer(depth: Int) = """{"a":""".repeat(depth) + "1" + "}".repeat(depth)

        jsonObject(answer(32)).shouldNotBeNull()
        jsonObject(answer(33)).shouldBeNull()
        jsonObject("""{"a":${"[".repeat(31)}${"]".repeat(31)}}""").shouldNotBeNull()
        jsonObject("""{"a":${"[".repeat(32)}${"]".repeat(32)}}""").shouldBeNull()
    }

    /** VirusTotal lists nearly a hundred scanners, each an object of its own. */
    @Test
    fun jsonObject_manyObjectsSideBySide_isRead() {
        jsonObject("""{"x":[${List(5_000) { """{"y":[]}""" }.joinToString()}]}""").shouldNotBeNull()
    }

    @Test
    fun jsonObject_bracketsInsideAText_dontCount() {
        val brackets = "[{".repeat(100)
        jsonObject("""{"a":"$brackets"}""")?.get("a").text() shouldBe brackets
        // An escaped quotation mark doesn't end the text, an escaped backslash before one does.
        jsonObject("""{"a":"\"$brackets"}""")?.get("a").text() shouldBe "\"$brackets"
        jsonObject("""{"a":"\\","b":${"[".repeat(40)}${"]".repeat(40)}}""").shouldBeNull()
    }

    @Test
    fun jsonObject_whatIsNoObject_isNoAnswer() {
        for (body in listOf("", "[]", "1", "<html></html>", """{"a":""", "{\"a\":1}}", "]".repeat(10))) {
            withClue(body) { jsonObject(body).shouldBeNull() }
        }
    }
}
