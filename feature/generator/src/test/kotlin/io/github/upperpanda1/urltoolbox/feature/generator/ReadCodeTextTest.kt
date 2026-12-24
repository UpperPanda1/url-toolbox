package io.github.upperpanda1.urltoolbox.feature.generator

import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With the real link engine: what the code says must be what a person expects from what they typed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ReadCodeTextTest {
    private val engine by lazy { UrlEngineFactory.create() }
    private val read = ReadCodeText({ engine }, Dispatchers.Unconfined)

    @Before
    fun setUp() = initOkHttpForTests()

    private fun typed(
        input: String,
        keep: Set<String> = emptySet(),
    ) = runBlocking { read(input, asGiven = false, keep) }.shouldBeInstanceOf<CodeText.Ready>()

    private fun given(input: String) =
        runBlocking { read(input, asGiven = true, emptySet()) }.shouldBeInstanceOf<CodeText.Ready>()

    @Test
    fun nothingOrOnlySpace_isEmpty() {
        for (input in listOf("", "  \n\t ")) {
            runBlocking { read(input, asGiven = false, emptySet()) } shouldBe CodeText.Empty
        }
    }

    @Test
    fun aLink_isCleaned_andSaysWhatWasTakenOff() {
        val ready = typed("https://shop.example.com/sale?utm_source=mail&size=9")

        ready.text shouldBe "https://shop.example.com/sale?size=9"
        ready.payload shouldBe Payload.Link("https://shop.example.com/sale?size=9")
        ready.inspection
            .shouldNotBeNull()
            .removedParams
            .map { it.name } shouldBe listOf("utm_source")
    }

    /** A poster's code needs its campaign parts. */
    @Test
    fun aPartThatWasPutBack_isInTheCode() {
        typed("https://shop.example.com/sale?utm_source=mail", keep = setOf("utm_source")).text shouldBe
            "https://shop.example.com/sale?utm_source=mail"
    }

    /** Without it a phone shows the code as text, with nothing to tap. */
    @Test
    fun aLinkWithoutHttps_getsIt() {
        typed("example.org").text shouldBe "https://example.org/"
        typed("www.example.org/a?b=c").text shouldBe "https://www.example.org/a?b=c"
    }

    @Test
    fun aWrappedLink_isTakenOut() {
        typed("https://www.google.com/url?q=https://www.example.org/lemon&sa=U").text shouldBe
            "https://www.example.org/lemon"
    }

    @Test
    fun spaceAroundIt_isNotInTheCode() {
        typed("  https://example.org/a \n").text shouldBe "https://example.org/a"
        typed("\nTable 12 \n").text shouldBe "Table 12"
    }

    /** Anything that isn't one link is left alone, whatever is in it. */
    @Test
    fun anyOtherText_isUsedAsTyped() {
        val texts =
            listOf(
                "see example.org tonight",
                "https://example.org/?utm_source=a and https://example.net/",
                "Look: https://shop.example.com/sale?utm_source=mail",
                "notes.txt",
                "line one\r\n\r\nline  two",
                "http://",
                "বাংলা 🐛",
                "192",
            )
        for (text in texts) {
            withClue(text) {
                val ready = typed(text)
                ready.text shouldBe text
                ready.payload shouldBe Payload.Text(text)
                ready.inspection.shouldBeNull()
            }
        }
    }

    /** Someone who knows the formats can type them; the app shows it knows what they are. */
    @Test
    fun aTypedCode_isUsedAsTyped_andRecognised() {
        typed(WIFI).let {
            it.text shouldBe WIFI
            it.payload.shouldBeInstanceOf<Payload.Wifi>().ssid shouldBe "Cafe Pixel"
        }
        typed("mailto:ada@example.org?subject=Hi").let {
            it.text shouldBe "mailto:ada@example.org?subject=Hi"
            it.payload.shouldBeInstanceOf<Payload.Email>()
            it.inspection.shouldBeNull()
        }
    }

    @Test
    fun aDangerousLink_keepsItsWarning() {
        typed("https://paypa1.com/login").inspection?.verdict shouldBe Verdict.DANGER
        typed("http://192.168.1.1/setup").let {
            it.text shouldBe "http://192.168.1.1/setup"
            it.inspection?.verdict shouldBe Verdict.CAUTION
        }
    }

    /** From a result: the parts that are still in it are there because the reader wanted them. */
    @Test
    fun aGivenLink_isNotCleanedAgain() {
        val link = "https://shop.example.com/sale?utm_source=mail"

        given(link).let {
            it.text shouldBe link
            it.payload shouldBe Payload.Link(link)
            it.inspection.shouldNotBeNull().removedParams shouldBe emptyList()
        }
    }

    /** A code that is made again must be the same code, down to its odd line ends. */
    @Test
    fun aGivenCode_isKeptToTheLastCharacter() {
        val card = "BEGIN:VCARD\r\nVERSION:3.0\nFN:Ada\r\nX-ODD:1\r\nEND:VCARD\r\n"

        given(card).let {
            it.text shouldBe card
            it.payload.shouldBeInstanceOf<Payload.Contact>().name shouldBe "Ada"
        }
        given(" spaced ").text shouldBe " spaced "
        given("example.org").text shouldBe "example.org"
        given("http://").payload shouldBe Payload.Text("http://")
    }

    @Test
    fun aVeryLongText_isNoTrouble() {
        val text = "lemon tart ".repeat(1_000).trim()

        typed(text).text shouldBe text
    }

    private companion object {
        const val WIFI = "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;"
    }
}
