package io.github.upperpanda1.urltoolbox.core.url.clean

import io.github.upperpanda1.urltoolbox.core.url.ParseResult
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.UrlParser
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.security.MessageDigest
import kotlin.system.measureNanoTime

class UrlCleanerTest {
    private val bundled = BundledRules.load()
    private val cleaner = UrlCleaner(bundled)

    private fun parsed(url: String): ParsedHttpUrl = UrlParser.parse(url).shouldBeInstanceOf<ParseResult.Http>().url

    private fun clean(
        url: String,
        c: UrlCleaner = cleaner,
    ) = c.clean(parsed(url))

    @Test
    fun clean_utmParams_removedByGlobalRules() {
        val result = clean("https://ex.com/a?utm_source=x&id=7&utm_medium=y")

        result.url shouldBe "https://ex.com/a?id=7"
        result.removed.map { it.name } shouldBe listOf("utm_source", "utm_medium")
        result.removed.first().value shouldBe "x"
        result.removed.first().ruleSource shouldBe "clearurls:globalRules"
    }

    @Test
    fun clean_keptParam_staysWithItsEncodingAndPlace() {
        val result =
            cleaner.clean(
                parsed("https://ex.com/a?utm_source=x%20y&id=7&utm_medium=z"),
                keep = setOf("utm_source"),
            )

        result.url shouldBe "https://ex.com/a?utm_source=x%20y&id=7"
        result.removed.map { it.name } shouldBe listOf("utm_medium")
    }

    @Test
    fun clean_keptRawRuleMatch_staysInThePath() {
        val url = "https://www.amazon.com/dp/B000/ref=sr_1_1?th=1"
        val removedPart = clean(url).removed.single { it.name.contains("ref=") }.name

        val result = cleaner.clean(parsed(url), keep = setOf(removedPart))

        result.url shouldBe "https://www.amazon.com/dp/B000/ref=sr_1_1"
    }

    @Test
    fun clean_keepUnknownName_changesNothing() {
        cleaner.clean(parsed("https://ex.com/a?utm_source=x"), keep = setOf("nope")).url shouldBe "https://ex.com/a"
    }

    @Test
    fun clean_keepDoesNotStopUnwrapping() {
        val wrapper = "https://www.google.com/url?q=https%3A%2F%2Fexample.com%2Fp&sa=D"
        cleaner.clean(parsed(wrapper), keep = setOf("q", "sa")).url shouldBe "https://example.com/p"
    }

    @Test
    fun clean_amazonProduct_keepsDpPath() {
        clean("https://www.amazon.com/dp/B000?ref_=abc&tag=me-20&th=1").url shouldBe "https://www.amazon.com/dp/B000"
    }

    @Test
    fun clean_referralMarketingOff_keepsAffiliateTag() {
        val keepReferral = UrlCleaner(bundled, removeReferralMarketing = false)

        clean("https://www.amazon.com/dp/B000?ref_=abc&tag=me-20&th=1", keepReferral).url shouldBe
            "https://www.amazon.com/dp/B000?tag=me-20"
    }

    @Test
    fun clean_amazonRawRule_removesRefPathSegment() {
        val result = clean("https://www.amazon.com/dp/B000/ref=sr_1_1?psc=1")

        result.url shouldBe "https://www.amazon.com/dp/B000?psc=1"
        result.removed.map { it.name } shouldBe listOf("/ref=sr_1_1")
    }

    /** ClearURLs gave up on it on 2026-12-21: Google's own pages need it now and then (their issue 554). */
    @Test
    fun clean_googlesSa_staysWhereItIsNoWrapper() {
        val result = clean("https://www.google.com/search?q=lemon&sa=X&ved=abc&utm_source=x")

        result.url shouldBe "https://www.google.com/search?q=lemon&sa=X"
        result.removed.map { it.name } shouldBe listOf("ved", "utm_source")
    }

    @Test
    fun clean_googleRedirect_unwraps() {
        val wrapper = "https://www.google.com/url?q=https%3A%2F%2Fexample.com%2Fp%3Futm_source%3Dx&sa=D"

        val result = clean(wrapper)

        result.url shouldBe "https://example.com/p"
        result.unwrappedFrom shouldBe wrapper
        result.removed.map { it.name } shouldBe listOf("utm_source")
    }

    @Test
    fun clean_redirectToNonWebLink_isNotUnwrapped() {
        // A wrapper pointing at javascript: stays as it is, so the inspector judges the wrapper.
        // Google's adurl= redirection accepts any target, so this checks our own guard.
        val result = clean("https://www.google.com/pagead?adurl=javascript%3Aalert(1)")

        result.unwrappedFrom.shouldBeNull()
        result.unreadableRedirect shouldBe "javascript:alert(1)"
    }

    @Test
    fun clean_redirectTarget_decodedOnlyAsFarAsTheRedirectorDoes() {
        // One decode gives https://paypal.com%2F@evil.com, which a browser opens on evil.com.
        // Decoding again would hide the userinfo trick and show paypal.com.
        val result = clean("https://www.google.com/url?q=https%3A%2F%2Fpaypal.com%25%32%46@evil.com")

        parsed(result.url).asciiHost shouldBe "evil.com"
    }

    @Test
    fun clean_doubleEncodedRedirectTarget_stillUnwraps() {
        val result = clean("https://www.google.com/url?q=https%253A%252F%252Fexample.com%252Fp")

        result.url shouldBe "https://example.com/p"
    }

    @Test
    fun clean_redirectTargetWithSupplementaryCharacter_keepsTheRealHost() {
        val result =
            clean("https://www.google.com/url?q=https%3A%2F%2Fpaypal.com%F0%9D%90%B1.evil.com%2F%2541")

        parsed(result.url).registrableDomain shouldBe "evil.com"
    }

    @Test
    fun clean_unreadableRedirectTarget_isReported() {
        val result = clean("https://www.google.com/pagead?adurl=%2F%2Fevil.com%2Fx")

        result.unwrappedFrom.shouldBeNull()
        result.unreadableRedirect shouldBe "//evil.com/x"
    }

    @Test
    fun clean_exceptionMatched_leavesUrl() {
        val url = "https://accounts.google.com/signin/oauth/x?utm_source=x"

        clean(url).url shouldBe url
        clean(url).removed.shouldBeEmpty()
    }

    @Test
    fun clean_completeProvider_isReportedAndLeftAlone() {
        val url = "https://kevinroebert.gitlab.io/ClearUrls/void/block.svg"

        val result = clean(url)

        result.blockedByProvider shouldBe "ClearURLsTestBlock"
        result.url shouldBe url
    }

    /** Nothing goes without being listed: a rule that came before the ad host's had already taken a part out. */
    @Test
    fun clean_completeProvider_leavesTheLinkWhole() {
        val rules =
            RuleSet.parse(
                "test",
                """{"providers":{"all":{"urlPattern":".*","rules":["utm_source"]},
                    "ads":{"urlPattern":"ads\\.example","completeProvider":true}}}""",
            )
        val link = (UrlParser.parse("https://ads.example/?utm_source=x&a=1") as ParseResult.Http).url

        val result = UrlCleaner(listOf(rules)).clean(link)

        result.url shouldBe "https://ads.example/?utm_source=x&a=1"
        result.removed.shouldBeEmpty()
    }

    @Test
    fun clean_fragmentParams_removed() {
        clean("https://ex.com/#utm_source=x&a=1").url shouldBe "https://ex.com/#a=1"
    }

    @Test
    fun clean_allParamsRemoved_dropsQuestionMarkAndHash() {
        clean("https://ex.com/p?utm_source=x#utm_medium=y").url shouldBe "https://ex.com/p"
    }

    @Test
    fun clean_plainFragment_kept() {
        clean("https://ex.com/p?utm_source=x#section-2").url shouldBe "https://ex.com/p#section-2"
    }

    @Test
    fun clean_noTrackers_returnsSameString() {
        val result = clean("https://ex.com/a?b=1")

        result.url shouldBe "https://ex.com/a?b=1"
        result.removed.shouldBeEmpty()
        result.unwrappedFrom.shouldBeNull()
    }

    @Test
    fun clean_keptParams_keepOrderAndEncoding() {
        clean("https://ex.com/s?q=a%20b&utm_source=x&z=%E2%9C%93&bare").url shouldBe
            "https://ex.com/s?q=a%20b&z=%E2%9C%93&bare"
    }

    @Test
    fun clean_encodedTrackerName_removed() {
        clean("https://ex.com/a?utm%5Fsource=x&id=1").url shouldBe "https://ex.com/a?id=1"
    }

    @Test
    fun clean_malformedPercentEncoding_doesNotThrow() {
        clean("https://ex.com/a?bad=%E2%9&utm_source=x").url shouldBe "https://ex.com/a?bad=%E2%9"
    }

    @Test
    fun clean_nestedWrappers_unwrapAtMostFiveTimes() {
        var url = "https://example.com/end"
        repeat(7) { url = "https://www.google.com/url?q=" + java.net.URLEncoder.encode(url, "UTF-8") }

        val result = clean(url)

        // Stops after five unwraps instead of looping, and still reports where it started.
        result.unwrappedFrom shouldBe url
        result.url.startsWith("https://www.google.com/url?q=") shouldBe true
    }

    @Test
    fun clean_laterRuleSetOverridesProviderWithSameName() {
        val override =
            RuleSet.parse(
                "urltoolbox",
                """{"providers":{"globalRules":{"urlPattern":".*","rules":["id"]}}}""",
            )

        val result = clean("https://ex.com/a?utm_source=x&id=7", UrlCleaner(bundled + override))

        result.url shouldBe "https://ex.com/a?utm_source=x"
        result.removed.single().ruleSource shouldBe "urltoolbox:globalRules"
    }

    @Test
    fun clean_8kbQuery_finishesUnder50ms() {
        val url = "https://ex.com/a?" + (1..1_000).joinToString("&") { "p$it=v$it" }
        clean(url) // warm-up

        val nanos = measureNanoTime { clean(url) }

        (nanos / 1_000_000) shouldBeLessThan 50L
    }

    @Test
    fun ruleSet_snapshotHashMatches() {
        val bytes = checkNotNull(javaClass.getResourceAsStream("/rules/clearurls.min.json")).readBytes()
        val expected =
            checkNotNull(javaClass.getResourceAsStream("/rules/clearurls.sha256"))
                .bufferedReader()
                .readText()
                .trim()

        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        actual shouldBe expected
    }

    @Test
    fun ruleSet_everyBundledPatternCompiles() {
        bundled.flatMap { it.compileErrors() }.shouldBeEmpty()
    }

    @Test
    fun ruleSet_parse_ignoresUnknownKeysAndMissingLists() {
        val set = RuleSet.parse("t", """{"providers":{"p":{"urlPattern":"^https?://x\\.com","extra":1}},"v":2}""")

        set.providerNames() shouldBe listOf("p")
    }

    @Test
    fun clean_wrappersClearUrlsMisses_areUnwrapped() {
        for ((wrapped, target) in listOf(
            "https://nam02.safelinks.protection.outlook.com/?url=https%3A%2F%2Fexample.com%2Fa&data=05%7C01" to
                "https://example.com/a",
            "https://slack-redir.net/link?url=https%3A%2F%2Fexample.com%2Fa" to "https://example.com/a",
            "https://l.threads.com/?u=https%3A%2F%2Fexample.com%2Fa&e=x" to "https://example.com/a",
            "https://exit.sc/?url=https%3A%2F%2Fexample.com%2Fa" to "https://example.com/a",
            "https://www.bing.com/ck/a?!&&p=1&u=a1aHR0cHM6Ly9leGFtcGxlLmNvbS9h&ntb=1" to "https://example.com/a",
            "https://urldefense.com/v3/__https://example.com/a__;!!abc" to "https://example.com/a",
            "https://www.google.com/amp/s/example.com/a" to "https://example.com/a",
        )) {
            withClue(wrapped) { clean(wrapped).url shouldBe target }
        }
    }

    @Test
    fun clean_lookalikeOfAWrapper_isNotUnwrapped() {
        for (url in listOf(
            "https://slack-redir.net.evil.example/link?url=https%3A%2F%2Fexample.com",
            "https://safelinks.protection.outlook.com.evil.example/?url=https%3A%2F%2Fexample.com",
            "https://urldefense.com/v3/__https://example.com/a*b__;!!abc",
            "https://www.bing.com/ck/a?u=a1bm90IGEgbGluaw",
        )) {
            withClue(url) { clean(url).unwrappedFrom.shouldBeNull() }
        }
    }

    @Test
    fun clean_clickIdsClearUrlsMisses_areRemoved() {
        val ids =
            "ttclid gbraid wbraid gad_source gad_campaignid li_fat_id _hsmi epik rdt_cid ScCid igsh igshid _kx " +
                "pk_campaign pk_kwd matomo_campaign"
        val names = ids.split(' ')
        val result = clean("https://ex.com/p?id=7&" + names.joinToString("&") { "$it=1" } + "&page=2")

        result.url shouldBe "https://ex.com/p?id=7&page=2"
        result.removed.map { it.name } shouldBe names
    }

    /** What each site adds when a link is shared, beside what the page itself needs, which stays. */
    @Test
    fun clean_sharedLinksOfBigSites_loseWhatTheSiteAdded() {
        for ((shared, page) in listOf(
            "https://www.tiktok.com/@u/video/1?is_from_webapp=1&sender_device=pc&web_id=2&share_item_id=3&lang=en" to
                "https://www.tiktok.com/@u/video/1?lang=en",
            "https://www.threads.com/@u/post/abc?xmt=AQF0&slof=1" to "https://www.threads.com/@u/post/abc",
            "https://www.linkedin.com/posts/x-1?utm_source=share&rcm=ACoAA&trackingCode=2" to
                "https://www.linkedin.com/posts/x-1",
            "https://www.ebay.com/itm/1?mkcid=16&mkevt=1&mkrid=711&ssspo=a&sssrc=2&ssuid=b&media=COPY&var=9" to
                "https://www.ebay.com/itm/1?var=9",
            "https://www.ebay.co.uk/itm/1?itmmeta=01&amdata=enc&_skw=lamp" to "https://www.ebay.co.uk/itm/1",
            "https://www.aliexpress.com/item/1.html?pdp_npi=4&algo_exp_id=x&curPageLogUid=y&sku_id=3" to
                "https://www.aliexpress.com/item/1.html?sku_id=3",
            "https://www.temu.com/lamp-g-601.html?_x_sessn_id=a&refer_page_sn=1&_oak_region=2&_bg_fs=1&sku_id=3" to
                "https://www.temu.com/lamp-g-601.html?sku_id=3",
            "https://www.bbc.co.uk/news/articles/abc?at_medium=RSS&at_campaign=KARANGA&xtor=ES-2#x" to
                "https://www.bbc.co.uk/news/articles/abc#x",
            "https://www.instagram.com/p/abc/?igsi=x&dlrf=1&img_index=2" to
                "https://www.instagram.com/p/abc/?img_index=2",
            "https://www.youtube.com/watch?v=abc&source_ve_path=MjM&embeds_referring_euri=x&t=30" to
                "https://www.youtube.com/watch?v=abc&t=30",
            "https://open.spotify.com/track/1?pi=x&dlsi=y&context=spotify%3Aalbum%3A2" to
                "https://open.spotify.com/track/1?context=spotify%3Aalbum%3A2",
            "https://www.facebook.com/x/posts/1?__cft__[0]=AZ&rdid=a&share_url=b&comment_id=3" to
                "https://www.facebook.com/x/posts/1?comment_id=3",
            "https://www.nytimes.com/2026/01/01/x.html?referringSource=a&sgrp=c&unlocked_article_code=1.b" to
                "https://www.nytimes.com/2026/01/01/x.html?unlocked_article_code=1.b",
            "https://www.google.com/maps/place/X/@1,2,15z/data=!3m1?entry=ttu&g_ep=EgoyMDI" to
                "https://www.google.com/maps/place/X/@1,2,15z/data=!3m1?entry=ttu",
        )) {
            withClue(shared) { clean(shared).url shouldBe page }
        }
    }

    /** The same names mean something else on another site. */
    @Test
    fun clean_namesOfOneSite_stayOnOthers() {
        for (url in listOf(
            "https://ex.com/a?media=print&refer=2&pi=3&xmt=4&_skw=5&rcm=6&web_id=7",
            "https://nottiktok.com/@u/video/1?refer=1",
            "https://www.tiktok.com/search?q=cats&t=1",
            "https://www.ebay.com/sch/i.html?_skw=lamp",
            "https://www.temu.com/search_result.html?search_key=lamp&_x_sessn_id=1",
        )) {
            withClue(url) { clean(url).url shouldBe url }
        }
    }

    /** Whether the shop pays somebody for the visit is the reader's to decide, as on Amazon. */
    @Test
    fun clean_affiliateNumbersOfEbayAndAliExpress_followTheSetting() {
        val generous = UrlCleaner(bundled, removeReferralMarketing = false)
        for ((url, page) in listOf(
            "https://www.ebay.com/itm/1?campid=533&customid=c&toolid=10001" to "https://www.ebay.com/itm/1",
            "https://www.aliexpress.com/item/1.html?aff_fcid=a&aff_short_key=b" to
                "https://www.aliexpress.com/item/1.html",
        )) {
            withClue(url) {
                clean(url).url shouldBe page
                clean(url, generous).url shouldBe url
            }
        }
    }

    @Test
    fun clean_mailAndAdNumbersClearUrlsMisses_areRemoved() {
        val names =
            (
                "at_medium at_campaign at_custom1 _branch_match_id _branch_referrer _bhlid cm_mmc cm_mmca1 gclsrc " +
                    "guccounter guce_referrer guce_referrer_sig hsa_cam hsa_grp irclickid irgwc tw_source ysclid"
            ).split(' ')

        val result = clean("https://ex.com/p?id=7&" + names.joinToString("&") { "$it=1" } + "&page=2")

        result.url shouldBe "https://ex.com/p?id=7&page=2"
        result.removed.map { it.name } shouldBe names
    }

    @Test
    fun clean_steamsWarningPage_isUnwrapped() {
        val wrapped = "https://steamcommunity.com/linkfilter/?u=https%3A%2F%2Fexample.com%2Fa"

        clean(wrapped).url shouldBe "https://example.com/a"
    }
}
