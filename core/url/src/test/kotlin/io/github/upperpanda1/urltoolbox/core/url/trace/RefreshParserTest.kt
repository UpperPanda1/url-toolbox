package io.github.upperpanda1.urltoolbox.core.url.trace

import io.kotest.assertions.withClue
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
    fun findMetaRefresh_readsAttributesInAnyOrderAndCase() {
        val html =
            """<html><head><meta charset="utf-8"><META CONTENT='0; URL=/next' HTTP-EQUIV="Refresh">""" +
                """<meta name=author content="0;url=/second"></head>"""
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

    /** As measured in Chromium, 2026-12-26: the shortest wait wins, in whole seconds, and of equal ones the last. */
    @Test
    fun findMetaRefresh_several_theOneABrowserFollows() {
        fun refresh(content: String) = "<meta http-equiv=refresh content='$content'>"
        val real = refresh("0;url=https://real.org/")
        val other = refresh("0;url=https://other.org/")
        RefreshParser.findMetaRefresh(real + other, base) shouldBe "https://other.org/"
        RefreshParser.findMetaRefresh(refresh("1;url=https://other.org/") + real, base) shouldBe "https://real.org/"
        RefreshParser.findMetaRefresh(real + refresh("1;url=https://other.org/"), base) shouldBe "https://real.org/"
        val fractions = refresh("0.2;url=https://real.org/") + refresh("0.7;url=https://other.org/")
        RefreshParser.findMetaRefresh(fractions, base) shouldBe "https://other.org/"
        // One without a link loads the page again. It counts like the others.
        RefreshParser.findMetaRefresh(refresh("30") + real, base) shouldBe "https://real.org/"
        RefreshParser.findMetaRefresh(real + refresh("0"), base).shouldBeNull()
        // A wait too long to count isn't no wait.
        RefreshParser.findMetaRefresh(
            refresh("99999999999;url=https://other.org/") + refresh("5;url=/b"),
            base,
        ) shouldBe
            "https://example.com/b"
        // These say nothing.
        for (nothing in listOf("", "soon", "0;url=javascript:x()")) {
            RefreshParser.findMetaRefresh(real + refresh(nothing), base) shouldBe "https://real.org/"
        }
        RefreshParser.findMetaRefresh("<meta http-equiv=refresh>$real<meta http-equiv=refresh content>", base) shouldBe
            "https://real.org/"
    }

    @Test
    fun find_headerAndPage_areJudgedTogether() {
        val page = "<meta http-equiv=refresh content='1;url=https://page.org/'>"
        RefreshParser.find("30", page, base) shouldBe "https://page.org/"
        RefreshParser.find("0;url=https://header.org/", page, base) shouldBe "https://header.org/"
        RefreshParser.find("1;url=https://header.org/", page, base) shouldBe "https://page.org/"
        RefreshParser.find("0;url=https://header.org/", null, base) shouldBe "https://header.org/"
        RefreshParser.find(null, page, base) shouldBe "https://page.org/"
        RefreshParser.find("0", page, base).shouldBeNull()
    }

    /** Each of these went nowhere in Chromium, 2026-12-26. Following one would show a destination nobody gets to. */
    @Test
    fun findMetaRefresh_textThatOnlyLooksLikeATag_isIgnored() {
        val tag = "<meta http-equiv=refresh content='0;url=https://shown.org/'>"
        for (html in listOf(
            "<p title=\"$tag\">x</p>",
            "</p title=\"$tag\">",
            "<title>$tag</title>",
            "<title></titles>$tag</title>",
            "<textarea>$tag</textarea>",
            "<style>$tag</style>",
            "<iframe>$tag</iframe>",
            "<xmp>$tag</xmp>",
            "<noembed>$tag</noembed>",
            "<noframes>$tag</noframes>",
            "<plaintext>$tag",
            "<template>$tag</template>",
            "<template><template></template>$tag</template>",
            "<script>'</scripty>$tag'</script>",
            "<script><!--<script></script>$tag--></script>",
            "<!--!>$tag-->",
            "<meta http-equiv=' refresh ' content='0;url=https://shown.org/'>",
            tag.dropLast(1),
        )) {
            withClue(html) { RefreshParser.findMetaRefresh(html, base).shouldBeNull() }
        }
    }

    /** Each of these led Chromium to real.org, 2026-12-26. Missing one would call the page the destination. */
    @Test
    fun findMetaRefresh_whateverComesBefore_isFound() {
        val tag = "<meta http-equiv=refresh content='0;url=https://real.org/'>"
        for (html in listOf(
            "<script></script >$tag",
            "<script></script x>$tag",
            "<script><!-- </script>$tag",
            "<script><!--><script></script>$tag",
            "<scripts>$tag",
            "<p title='<script'>$tag",
            "<p title='<!--'>$tag",
            "<p title='<noscript'>$tag",
            "<!-- a --!>$tag",
            "<!--->$tag",
            "<!DOCTYPE html \"x>$tag",
            "<?x \"?>$tag",
            "</ x'>$tag",
            "</>$tag",
            "</p title='>'>$tag",
            "a < b $tag",
            "<template></template>$tag",
            "</template>$tag",
            "<meta http-equiv='re&#102;resh' content='0;url=https://real.org/'>",
            "<meta a/http-equiv=refresh content='0;url=https://real.org/'>",
        )) {
            withClue(html) { RefreshParser.findMetaRefresh(html, base) shouldBe "https://real.org/" }
        }
    }

    /** The address as a browser reads it: spaces around it and line breaks in it don't count. */
    @Test
    fun findMetaRefresh_addressWrittenOddly_isReadAsABrowserDoes() {
        for (link in listOf(
            "ht\ntps://real.org/",
            "ht&#9;tps://real.org/",
            "ht&Tab;tps://real.org/",
            "&#104ttps://real.org/",
            "&#X68ttps://real.org/",
            "https&colon;&sol;&sol;real&period;org/",
            "\u0001https://real.org/",
            "https:\\\\real.org\\",
        )) {
            val html = "<meta http-equiv=refresh content='0;url=$link'>"
            withClue(link) { RefreshParser.findMetaRefresh(html, base) shouldBe "https://real.org/" }
        }
        RefreshParser.parse("0;url=java\tscript:alert(1)", base).shouldBeNull()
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
            "<script>" + "<!--".repeat(16_000),
            "<title>" + "</titles".repeat(8_000),
            "<template>".repeat(6_500),
            "<p a='&'>".repeat(7_000),
        )) {
            measureTimeMillis { RefreshParser.findMetaRefresh(html, base) } shouldBeLessThan 1_000
        }
    }
}
