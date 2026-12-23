package io.github.upperpanda1.urltoolbox.core.ui

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UrlDisplayTest {
    private val wj = '\u2060'
    private val zw = '\u200B'

    private fun UrlDisplay.slice(range: IntRange?) = range?.let { text.substring(it) }

    /** The display with every inserted joiner and break removed, and tokens left as they are. */
    private fun UrlDisplay.withoutJoins() = text.filter { it != wj && it != zw }

    @Test
    fun urlDisplayString_domain_isJoinedAndRanged() {
        val d = urlDisplayString("https://shop.example.co.uk/deal", "example.co.uk")

        d.slice(d.domain) shouldBe "e${wj}x${wj}a${wj}m${wj}p${wj}l${wj}e$wj.${wj}c${wj}o$wj.${wj}u${wj}k"
        d.withoutJoins() shouldBe "https://shop.example.co.uk/deal"
    }

    @Test
    fun urlDisplayString_breakOpportunities_followSeparatorsOutsideTheDomain() {
        val d = urlDisplayString("https://a.example.com/p?x=1&y=2#top", "example.com")

        val domainText = d.slice(d.domain)!!
        d.text.replace(domainText, "D") shouldBe "https:/$zw/${zw}a.D/${zw}p?${zw}x=${zw}1&${zw}y=${zw}2#${zw}top"
    }

    @Test
    fun urlDisplayString_separatorAtTheEnd_getsNoTrailingBreak() {
        urlDisplayString("https://example.com/", "example.com").text.last() shouldBe '/'
    }

    @Test
    fun urlDisplayString_domainOnlyMatchesTheEndOfTheHost() {
        // The same name in the path or in a subdomain is not the registrable domain.
        val d = urlDisplayString("https://example.com.evil.net/example.com", "evil.net")

        d.withoutJoins().substring(0, 28) shouldBe "https://example.com.evil.net"
        d.slice(d.domain)!!.filter { it != wj } shouldBe "evil.net"
        d.text.contains("example.com.") shouldBe true // no joiners in the look-alike subdomain
    }

    @Test
    fun urlDisplayString_hostIsMatchedCaseInsensitively() {
        val d = urlDisplayString("https://WWW.Example.COM/x", "example.com")

        d.slice(d.domain)!!.filter { it != wj } shouldBe "Example.COM"
    }

    @Test
    fun urlDisplayString_userInfoAndPort_areNotPartOfTheHost() {
        val d = urlDisplayString("https://user:pw@login.example.com:8443/a", "example.com")

        d.slice(d.domain)!!.filter { it != wj } shouldBe "example.com"
    }

    @Test
    fun urlDisplayString_domainNotInTheHost_hasNoRange() {
        urlDisplayString("https://example.org/", "example.com").domain.shouldBeNull()
        urlDisplayString("https://example.org/", null).domain.shouldBeNull()
        urlDisplayString("mailto:someone@example.com", "example.com").domain.shouldBeNull()
        // Only whole labels match: myexample.com is a different domain.
        urlDisplayString("https://myexample.com/", "example.com").domain.shouldBeNull()
    }

    @Test
    fun urlDisplayString_hiddenCharacter_becomesAVisibleToken() {
        val d = urlDisplayString("https://example.com/pa\u200Bth\u202Egnp.exe", "example.com")

        d.hidden.map { d.text.substring(it) } shouldBe listOf("U+200B", "U+202E")
        d.text.any { it == '\u202E' } shouldBe false
    }

    @Test
    fun urlDisplayString_hiddenCharacterInTheHost_isShownAndBreaksTheDomainMatch() {
        // A zero-width space inside the host means the host isn't the domain the engine named.
        val d = urlDisplayString("https://exam\u200Bple.com/", "example.com")

        d.hidden.size shouldBe 1
        d.domain.shouldBeNull()
    }

    @Test
    fun urlDisplayString_surrogatePairs_stayWhole() {
        val d = urlDisplayString("https://example.com/\uD83D\uDE00/", "example.com")

        d.withoutJoins() shouldBe "https://example.com/\uD83D\uDE00/"
        d.hidden.shouldBeEmpty()
    }

    @Test
    fun urlDisplayString_removedParts_areRangedInTheDisplayedText() {
        val url = "https://example.com/p?utm_source=x&id=1"
        val d = urlDisplayString(url, "example.com", removed = listOf(21..33))

        d.removed.map { range -> d.text.substring(range).filter { it != zw } } shouldBe
            listOf("?utm_source=x")
        urlDisplayString(url, "example.com", removed = listOf(35..38)).let { all ->
            all.text.substring(all.removed.single()) shouldBe "id=${zw}1"
        }
    }

    @Test
    fun urlDisplayString_property_removingJoinsGivesBackTheLink() =
        runTest {
            val pieces = listOf("a", "B", "/", "?", "&", "=", "#", ".", ":", "%2F", "\u00E9", "\uD83D\uDE00", "-")
            checkAll(Arb.list(Arb.element(pieces), 0..30).map { "https://x.example.com/" + it.joinToString("") }) {
                urlDisplayString(it, "example.com").withoutJoins() shouldBe it
            }
        }
}
