package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.ShortenBlock
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** With the real engine: what a person pastes, and what a service would get. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class LinkToShortenTest {
    private val engine by lazy { UrlEngineFactory.create() }

    @Before
    fun setUp() = initOkHttpForTests()

    private fun found(text: String) =
        firstLinkIn(text, engine.inspectAll(text)).shouldBeInstanceOf<LinkToShorten.Found>()

    @Test
    fun firstLinkIn_sendsTheCleanedAndUnwrappedLink() {
        found("https://shop.example.com/sale?utm_source=mail&id=7").link shouldBe "https://shop.example.com/sale?id=7"
        found("https://www.google.com/url?q=https://example.org/p&sa=D").link shouldBe "https://example.org/p"
        found("example.org/lemon").link shouldBe "https://example.org/lemon"
    }

    /** The engine puts the most worrying link first; for shortening the first one in the text is meant. */
    @Test
    fun firstLinkIn_severalLinks_takesTheFirstInTheText() {
        val text = "Recipe: https://example.org/lemon and beware of https://paypa1.com/login"

        engine.inspectAll(text).first().verdict shouldBe Verdict.DANGER
        found(text).link shouldBe "https://example.org/lemon"
    }

    @Test
    fun firstLinkIn_noLink() {
        firstLinkIn("hello there", engine.inspectAll("hello there")) shouldBe LinkToShorten.NoLink
    }

    @Test
    fun firstLinkIn_whatCannotBeShortened_saysWhy() {
        found("https://bit.ly/3xYz").block shouldBe ShortenBlock.AlreadyShort
        found("http://192.168.1.1/setup").block shouldBe ShortenBlock.HomeNetwork
        found("mailto:ada@example.com").block shouldBe ShortenBlock.NotWeb
        found("https://example.org/lemon").block.shouldBeNull()
        found("https://user:secret@example.org/").run {
            block.shouldBeNull()
            inspection.verdict shouldBe Verdict.DANGER
        }
    }

    private val short = "https://example.org/"

    @Test
    fun holdOf_onlyWhatTheChosenServiceMinds() {
        val long = "https://example.org/".padEnd(5_000, 'a')
        holdOf(ShortenerId.IS_GD, long, "", null).shouldBeNull()
        holdOf(ShortenerId.IS_GD, long + "a", "", null) shouldBe Hold.TooLong(ShortenerId.IS_GD)
        holdOf(ShortenerId.SPOO_ME, long + "a", "", null).shouldBeNull()

        holdOf(ShortenerId.IS_GD, short, "abcd", null) shouldBe
            Hold.EndingDoesNotFit(ShortenerId.IS_GD, requireNotNull(ShortenerId.IS_GD.ending))
        holdOf(ShortenerId.SPOO_ME, short, "abcd", null).shouldBeNull()
        holdOf(ShortenerId.TINYURL, short, "a b", null).shouldBeNull()
        holdOf(ShortenerId.IS_GD, short, "", null).shouldBeNull()

        val later = Instant.parse("2026-12-23T14:32:00Z")
        holdOf(ShortenerId.IS_GD, short, "", later) shouldBe Hold.Resting(ShortenerId.IS_GD, later)
    }
}
