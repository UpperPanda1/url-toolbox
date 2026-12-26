package io.github.upperpanda1.urltoolbox.core.url.trace

import io.kotest.assertions.withClue
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Test
import kotlin.system.measureTimeMillis

class ScriptRedirectTest {
    private fun assertAll(
        expected: Boolean,
        vararg pages: String,
    ) = pages.forEach { withClue(it.take(120)) { ScriptRedirect.sendsOn(it) shouldBe expected } }

    @Test
    fun sendsOn_almostEmptyPageThatSetsTheLocation() =
        assertAll(
            true,
            "<script>location.href='https://b.example/'</script>",
            "<script>window.location = \"https://b.example/\";</script>",
            "<SCRIPT>top.location.replace(target)</SCRIPT>",
            "<body><p>Redirecting…</p><script>setTimeout(()=>{document.location.assign(u)}, 3000)</script></body>",
        )

    @Test
    fun sendsOn_ordinaryPages_areNot() =
        assertAll(
            false,
            "",
            "<p>Hello</p>",
            "<script>if (location.href == '/x') go()</script>",
            "<script>var here = location.href;</script>",
            "<!-- <script>location.href='/x'</script> -->",
            "<template><script>location.href='/x'</script></template>",
            // A page with something to read: its script reacts to a button, say.
            "<p>" + "A real article with words in it. ".repeat(20) +
                "</p><script>function f(){location.href='/next'}</script>",
        )

    /** `<header>` begins like `<head>`: everything after it was once taken for the head, so most sites showed nothing. */
    @Test
    fun ordinaryPageWithAHeader_isADestination() {
        val page =
            "<html><head><title>News</title></head><body><header>Menu</header><p>" +
                "A real article with words in it. ".repeat(20) +
                "</p><script>function f(){location.href='/next'}</script>"
        assertAll(false, page)
        ScriptRedirect.mayHideMore(page + "<!--" + "x".repeat(65_536)) shouldBe false
    }

    /** With scripts on, nobody sees what a browser would show without them, nor a title or a style. */
    @Test
    fun sendsOn_wordsNobodySees_dontMakeItAPage() {
        val words = "Words that aren't shown. ".repeat(20)
        for (hidden in listOf("noscript", "title", "style", "template", "textarea")) {
            assertAll(true, "<$hidden>$words</$hidden><script>location.href='https://b.example/'</script>")
        }
    }

    @Test
    fun sendsOn_pageCutOffAtTheReadLimit_isNotJudged() {
        assertAll(false, "<script>location.href='/x';" + "x".repeat(65_536))
    }

    @Test
    fun sendsOn_hostilePage_isFast() {
        val html = "<script".repeat(9_000)
        measureTimeMillis { ScriptRedirect.sendsOn(html) } shouldBeLessThan 1_000
    }

    @Test
    fun sendsOn_onloadHandler_counts() =
        assertAll(
            true,
            "<body onload=\"location.href='https://b.example/'\">",
            "<img src=x onerror=\"location='//b.example'\">",
        )

    @Test
    fun hidesTheRest_cutOffPageWithNothingToReadYet() {
        val padding = "<!--" + "x".repeat(65_536) + "-->"
        ScriptRedirect.mayHideMore("<script>location.href='/x'</script>$padding") shouldBe true
        ScriptRedirect.mayHideMore(
            "<p>" + "Words to read. ".repeat(30) + "</p><script>location.href='/x'</script>$padding",
        ) shouldBe
            false
        ScriptRedirect.mayHideMore("<script>location.href='/x'</script>") shouldBe false
    }

    @Test
    fun sendsOn_thousandsOfOpenTags_isFast() {
        val html = "<script>location=1</script>" + "<".repeat(60_000)
        measureTimeMillis { ScriptRedirect.sendsOn(html) } shouldBeLessThan 1_000
    }
}
