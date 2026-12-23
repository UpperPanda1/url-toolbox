package io.github.upperpanda1.urltoolbox.core.ui

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test

class RemovedPartsTest {
    private fun crossedOut(
        link: String,
        cleaned: String,
    ) = removedParts(link, cleaned)?.map { link.substring(it) }

    @Test
    fun removedParts_eachRemovedParameter() {
        crossedOut("https://a.example/p?utm_source=x&id=1&gclid=2", "https://a.example/p?id=1") shouldBe
            listOf("?utm_source=x", "&gclid=2")
        crossedOut("https://a.example/p?utm_source=x#top", "https://a.example/p#top") shouldBe listOf("?utm_source=x")
    }

    @Test
    fun removedParts_pathAndFragmentParts() {
        crossedOut("https://a.example/dp/B0/ref=sr_1?tag=x", "https://a.example/dp/B0") shouldBe
            listOf("/ref=sr_1", "?tag=x")
        crossedOut("https://a.example/#utm_source=x", "https://a.example/") shouldBe listOf("#utm_source=x")
    }

    @Test
    fun removedParts_nothingRemoved_isEmpty() {
        crossedOut("https://a.example/p?id=1", "https://a.example/p?id=1") shouldBe emptyList()
    }

    @Test
    fun removedParts_anotherLink_isNull() {
        for (other in listOf("https://b.example/", "https://a.example/other", "https://a.example/p?id=2")) {
            withClue(other) { removedParts("https://a.example/p?id=1", other) shouldBe null }
        }
    }
}
