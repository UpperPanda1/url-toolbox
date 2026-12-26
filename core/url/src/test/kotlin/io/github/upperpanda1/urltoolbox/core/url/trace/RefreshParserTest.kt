package io.github.upperpanda1.urltoolbox.core.url.trace

import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.codepoints
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.system.measureTimeMillis

/** Cases follow the WHATWG "shared declarative refresh steps" one step at a time (M1b plan, fact F6). */
class RefreshParserTest {
    private val base = "https://example.com/dir/page"

    private fun parse(content: String) = RefreshParser.parse(content, base)

    @Test
    fun parse_timeSemicolonUrl_resolvesRelativeToBase() {
        parse("0;url=/a") shouldBe "https://example.com/a"
        parse("0; url=b") shouldBe "https://example.com/dir/b"
    }

    @Test
    fun parse_commaSeparatorAndUppercaseUrl_accepted() {
        parse("5, URL=https://other.org/x") shouldBe "https://other.org/x"
        parse("0;Url=https://other.org/y") shouldBe "https://other.org/y"
    }

    @Test
    fun parse_spacesAroundEquals_skipped() {
        parse("0 ;  url  =  https://other.org/z") shouldBe "https://other.org/z"
    }

    @Test
    fun parse_quotedUrl_unquotedAndTruncatedAtClosingQuote() {
        parse("0;url='https://other.org/q' trailing") shouldBe "https://other.org/q"
        parse("0;url=\"https://other.org/d\"") shouldBe "https://other.org/d"
    }

    @Test
    fun parse_unclosedQuote_takesTheRest() {
        parse("0;url='https://other.org/open") shouldBe "https://other.org/open"
    }

    @Test
    fun parse_noUrlPrefix_takesTheRestAsUrl() {
        parse("0; https://other.org/bare") shouldBe "https://other.org/bare"
    }

    @Test
    fun parse_prefixThatIsNotUrl_isPartOfTheUrl() {
        // "ur" without "l" jumps to parse with the whole remainder, so it's a relative link.
        parse("0;urx") shouldBe "https://example.com/dir/urx"
    }

    @Test
    fun parse_brokenPrefixBeforeEquals_takesTheWholeRemainder() {
        // "ur" then "=": the prefix broke off at "l", so the spec parses "ur=x", not "x".
        parse("0;ur=x") shouldBe "https://example.com/dir/ur=x"
    }

    @Test
    fun parse_separatorWithoutTime_isNoRefresh() {
        parse(";url=/x").shouldBeNull()
        parse(" , url=/x").shouldBeNull()
    }

    @Test
    fun parse_leadingDotTime_accepted() {
        parse(".5;url=/dot") shouldBe "https://example.com/dot"
        parse("1.5;url=/frac") shouldBe "https://example.com/frac"
    }

    @Test
    fun parse_noTime_isNoRefresh() {
        parse("url=/x").shouldBeNull()
        parse("").shouldBeNull()
    }

    @Test
    fun parse_badSeparatorAfterTime_isNoRefresh() {
        parse("1x;url=/y").shouldBeNull()
    }

    @Test
    fun parse_timeOnly_isNoRedirect() {
        // A refresh without a URL reloads the same page, which is not a redirect.
        parse("5").shouldBeNull()
        parse("5;  ").shouldBeNull()
    }

    @Test
    fun parse_javascriptUrl_isRefused() {
        parse("0;url=javascript:alert(1)").shouldBeNull()
        parse("0;url=JavaScript:alert(1)").shouldBeNull()
    }

    @Test
    fun parse_otherScheme_isReturnedForTheTracerToStop() {
        parse("0;url=intent://x#Intent;end") shouldBe "intent://x#Intent;end"
    }

    @Test
    fun findMetaRefresh_readsFirstRefreshMetaInAnyAttributeOrderAndCase() {
        val html =
            """<html><head><meta charset="utf-8"><META CONTENT='0; URL=/next' HTTP-EQUIV="Refresh">""" +
                """<meta http-equiv=refresh content="0;url=/second"></head>"""
        RefreshParser.findMetaRefresh(html, base) shouldBe "https://example.com/next"
    }

    /** A browser takes the first of two; reading the second would show another destination than the one it opens. */
    @Test
    fun findMetaRefresh_sameAttributeTwice_theFirstCounts() {
        val html = """<meta http-equiv=refresh content="0;url=https://real.org/" content="0;url=https://shown.org/">"""
        RefreshParser.findMetaRefresh(html, base) shouldBe "https://real.org/"
    }

    @Test
    fun findMetaRefresh_bracketInAnotherAttribute_doesNotEndTheTag() {
        val html = """<meta name="a > b" http-equiv="refresh" content="0;url=https://other.org/">"""
        RefreshParser.findMetaRefresh(html, base) shouldBe "https://other.org/"
        // A quote that doesn't begin a value is a letter like any other.
        val lone = """<meta name=it's http-equiv="refresh" content="0;url=https://other.org/">Don't wait<p>"""
        RefreshParser.findMetaRefresh(lone, base) shouldBe "https://other.org/"
        val less = """<meta http-equiv="refresh" content="0;url=https://other.org/?a=<b">"""
        RefreshParser.findMetaRefresh(less, base) shouldBe "https://other.org/?a=%3Cb"
    }

    /** One that says nothing to do is no refresh, so the browser goes on to the next; "reload me" is one. */
    @Test
    fun findMetaRefresh_firstOneThatSaysSomething_counts() {
        fun page(first: String) =
            """<meta http-equiv=refresh$first><meta http-equiv=refresh content="0;url=https://other.org/">"""
        for (first in listOf("", " content", " content=''", " content='soon'", " content='0;url=javascript:x()'")) {
            RefreshParser.findMetaRefresh(page(first), base) shouldBe "https://other.org/"
        }
        RefreshParser.findMetaRefresh(page(" content=30"), base).shouldBeNull()
    }

    @Test
    fun findMetaRefresh_commentMarksInAScript_hideNothing() {
        val tag = "<meta http-equiv=refresh content='0;url=https://other.org/'>"
        RefreshParser.findMetaRefresh("<script>var s = '<!--'</script>$tag", base) shouldBe "https://other.org/"
        RefreshParser.findMetaRefresh("<!-- <script> -->$tag", base) shouldBe "https://other.org/"
        RefreshParser.findMetaRefresh("<!-->$tag", base) shouldBe "https://other.org/"
    }

    @Test
    fun findMetaRefresh_decodesHtmlEntitiesInContent() {
        val html = """<meta http-equiv="refresh" content="0;url=https://other.org/?a=1&amp;b=2&#38;c=3">"""
        RefreshParser.findMetaRefresh(html, base) shouldBe "https://other.org/?a=1&b=2&c=3"
    }

    @Test
    fun findMetaRefresh_ignoresOtherMetaAndMissingContent() {
        RefreshParser.findMetaRefresh("""<meta name="refresh" content="0;url=/x">""", base).shouldBeNull()
        RefreshParser.findMetaRefresh("""<meta http-equiv="refresh">""", base).shouldBeNull()
        RefreshParser.findMetaRefresh("<p>no meta here</p>", base).shouldBeNull()
        RefreshParser.findMetaRefresh("""<metadata http-equiv="refresh" content="0;url=/x">""", base).shouldBeNull()
    }

    @Test
    fun findMetaRefresh_64kbOfJunk_isFastAndNull() {
        val junk = "<meta " + "a=\"b\" ".repeat(10_000) + "<div " + "x".repeat(20_000)
        val start = System.nanoTime()
        RefreshParser.findMetaRefresh(junk, base).shouldBeNull()
        check((System.nanoTime() - start) / 1_000_000 < 200) { "too slow" }
    }

    @Test
    fun findMetaRefresh_hugeAttributeNameWithoutValue_isFast() {
        // One long name with no "=" made a backtracking pattern retry from every letter: quadratic.
        val hostile = "<meta " + "a".repeat(60_000) + ">"
        val start = System.nanoTime()
        RefreshParser.findMetaRefresh(hostile, base).shouldBeNull()
        // Linear takes milliseconds once warm; the quadratic pattern took 37 s. 1 s allows a cold JVM.
        check((System.nanoTime() - start) / 1_000_000 < 1_000) { "too slow" }
    }

    @Test
    fun parse_neverThrows() {
        runBlocking {
            checkAll(2_000, Arb.string(0..200, Arb.codepoints())) { text ->
                RefreshParser.parse(text, base)
                RefreshParser.findMetaRefresh("<meta http-equiv=refresh content=\"$text\">", base)
            }
        }
    }

    @Test
    fun findMetaRefresh_insideACommentOrScript_isIgnored() {
        val tag = "<meta http-equiv=refresh content='0;url=https://b.example/'>"
        for (html in listOf("<!-- $tag -->", "<!-- never closed $tag", "<SCRIPT>var s = \"$tag\"</SCRIPT>")) {
            RefreshParser.findMetaRefresh(html, base) shouldBe null
        }
        RefreshParser.findMetaRefresh("<!-- old --> $tag", base) shouldBe "https://b.example/"
    }

    /** t.co names the real target in a noscript refresh; other sites use one to say "turn on JavaScript". */
    @Test
    fun findMetaRefresh_insideNoscript_countsOnlyWhenItLeavesTheSite() {
        fun noscript(url: String) = "<noscript><META http-equiv=\"refresh\" content=\"0;URL=$url\"></noscript>"
        RefreshParser.findMetaRefresh(noscript("https://b.example/"), "https://t.co/x") shouldBe "https://b.example/"
        RefreshParser.findMetaRefresh(noscript("https://m.a.example/nojs"), "https://www.a.example/") shouldBe null
    }

    @Test
    fun findMetaRefresh_thousandsOfOpenComments_isFast() {
        val html = "<!--".repeat(16_000)
        measureTimeMillis { RefreshParser.findMetaRefresh(html, base) } shouldBeLessThan 1_000
    }

    @Test
    fun findMetaRefresh_thousandsOfOpenMetaTags_isFast() {
        for (html in listOf(
            "<meta ".repeat(10_900),
            "<meta a='".repeat(7_000),
            "<meta a=\"".repeat(7_000) + "'",
            "<!-- -->".repeat(8_000),
            "<script></script>".repeat(3_800),
        )) {
            measureTimeMillis { RefreshParser.findMetaRefresh(html, base) } shouldBeLessThan 1_000
        }
    }
}
