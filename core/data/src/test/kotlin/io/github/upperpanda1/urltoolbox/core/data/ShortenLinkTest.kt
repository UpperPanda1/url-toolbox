package io.github.upperpanda1.urltoolbox.core.data

import android.database.sqlite.SQLiteFullException
import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric only for the database's own exceptions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
@OptIn(ExperimentalCoroutinesApi::class)
class ShortenLinkTest {
    private val sent = mutableListOf<Triple<ShortenerId, String, String?>>()
    private var answer: ShortenOutcome = ShortenOutcome.Made("https://spoo.me/x7Kq2a")
    private var storageFull = false
    private val stored = mutableListOf<NewShortLink>()
    private val links =
        object : ShortLinkRepository {
            override suspend fun save(link: NewShortLink): SavedItem {
                yield() // A place where a cancelled coroutine would stop.
                if (storageFull) throw SQLiteFullException()
                stored += link
                return item(link)
            }

            override suspend fun find(
                service: ShortenerId,
                longUrl: String,
            ): SavedItem? {
                if (storageFull) throw SQLiteFullException()
                return stored.lastOrNull { it.service == service && it.longUrl == longUrl && it.ending == null }?.let(
                    ::item,
                )
            }
        }
    private val shorten =
        ShortenLink({ service, link, ending, key ->
            sent += Triple(service, link, ending)
            sentKeys += key
            answer
        }, links) {
            keysRead += it
            storedKey
        }
    private val sentKeys = mutableListOf<ApiKey?>()
    private val keysRead = mutableListOf<KeyOwner>()
    private val key = ApiKey.of("made-up-key")!!
    private var storedKey: StoredKey = StoredKey.Readable(key)

    private fun item(link: NewShortLink) =
        SavedItem(
            1,
            ItemKind.SHORT_LINK,
            link.shortUrl,
            ContentType.URL,
            null,
            link.verdict,
            null,
            ItemSource.SHORTENER,
            1,
            0,
            0,
            link.service,
            link.longUrl,
        )

    private fun request(ending: String? = null) =
        ShortenRequest(ShortenerId.SPOO_ME, "https://example.org/lemon", ending, Verdict.LOOKS_OKAY)

    @Test
    fun aNewLink_isAskedForAndSaved() =
        runTest {
            val made = shorten(request(ending = "x7Kq2a")).shouldBeInstanceOf<ShortenResult.Made>()

            sent shouldContainExactly listOf(Triple(ShortenerId.SPOO_ME, "https://example.org/lemon", "x7Kq2a"))
            val link =
                NewShortLink(
                    ShortenerId.SPOO_ME,
                    "https://spoo.me/x7Kq2a",
                    "https://example.org/lemon",
                    "x7Kq2a",
                    Verdict.LOOKS_OKAY,
                )
            made.link shouldBe link
            made.saved shouldBe item(link)
            made.before shouldBe false
            stored shouldContainExactly listOf(link)
        }

    /** is.gd asks apps to keep its answers and not to ask for the same link again (plan F4). */
    @Test
    fun theSameLinkAgain_isNotSent() =
        runTest {
            shorten(request())
            answer = ShortenOutcome.Unreachable(timedOut = false)

            val again = shorten(request()).shouldBeInstanceOf<ShortenResult.Made>()

            again.before shouldBe true
            again.link.shortUrl shouldBe "https://spoo.me/x7Kq2a"
            again.saved.shouldNotBeNull()
            sent.size shouldBe 1
            stored.size shouldBe 1
        }

    @Test
    fun withAnEnding_alwaysAsks() =
        runTest {
            shorten(request())
            answer = ShortenOutcome.Made("https://spoo.me/lemon-tart")

            val made = shorten(request(ending = "lemon-tart")).shouldBeInstanceOf<ShortenResult.Made>()

            made.link.shortUrl shouldBe "https://spoo.me/lemon-tart"
            sent.size shouldBe 2
        }

    /** Review focus 5: the link exists now, so it is shown, and Save can be tried again. */
    @Test
    fun aFullPhone_stillGivesTheLink() =
        runTest {
            storageFull = true

            val made = shorten(request()).shouldBeInstanceOf<ShortenResult.Made>()

            made.link.shortUrl shouldBe "https://spoo.me/x7Kq2a"
            made.saved.shouldBeNull()
            shorten.save(made.link).shouldBeNull()
            storageFull = false
            shorten.save(made.link).shouldNotBeNull()
        }

    /** Review focus 3: once the service has answered the link exists, so leaving can't lose it. */
    @Test
    fun cancelledAfterTheAnswer_isStillSaved() =
        runTest {
            val asked = CompletableDeferred<Unit>()
            val slow =
                ShortenLink({ _, _, _, _ ->
                    asked.complete(Unit)
                    answer
                }, links) { StoredKey.None }
            val job = launch { slow(request()) }
            asked.invokeOnCompletion { job.cancel() }
            runCurrent()

            job.isCancelled shouldBe true
            stored.map { it.shortUrl } shouldContainExactly listOf("https://spoo.me/x7Kq2a")
        }

    @Test
    fun aRefusal_isPassedOnAndSavesNothing() =
        runTest {
            answer = ShortenOutcome.Busy(60)

            shorten(request()) shouldBe ShortenResult.Failed(ShortenOutcome.Busy(60))
            stored.shouldBeEmpty()
        }

    private fun withKey(
        service: ShortenerId,
        withKey: Boolean = true,
    ) = ShortenRequest(service, "https://example.org/lemon", null, Verdict.LOOKS_OKAY, withKey)

    @Test
    fun withAKey_itIsReadAndSent_andTheResultSaysSo() =
        runTest {
            val made = shorten(withKey(ShortenerId.T_LY)).shouldBeInstanceOf<ShortenResult.Made>()

            made.withKey shouldBe true
            keysRead shouldContainExactly listOf(KeyOwner.T_LY)
            sentKeys shouldContainExactly listOf(key)
        }

    @Test
    fun withoutAKey_noneIsReadOrSent() =
        runTest {
            shorten(
                withKey(ShortenerId.TINYURL, withKey = false),
            ).shouldBeInstanceOf<ShortenResult.Made>().withKey shouldBe
                false

            keysRead.shouldBeEmpty()
            sentKeys shouldContainExactly listOf(null)
        }

    /** M5b review focus 2: TinyURL would answer without the key, too, with a countdown page the screen said is gone. */
    @Test
    fun aKeyThatCanNotBeRead_sendsNothing() =
        runTest {
            for (nothing in listOf(StoredKey.Unreadable, StoredKey.None)) {
                storedKey = nothing
                shorten(withKey(ShortenerId.TINYURL)) shouldBe ShortenResult.KeyUnreadable
            }
            sent.shouldBeEmpty()
            stored.shouldBeEmpty()
        }

    /** M5b review focus 1: the earlier link has a countdown page. */
    @Test
    fun aLinkFromBeforeTheKey_isMadeAnew() =
        runTest {
            for (service in listOf(ShortenerId.TINYURL, ShortenerId.SPOO_ME)) {
                shorten(withKey(service, withKey = false))
                shorten(withKey(service)).shouldBeInstanceOf<ShortenResult.Made>().before shouldBe false
            }
            sent.size shouldBe 4
        }

    /** T.LY's links all come from the same kind of request, and each costs the person something. */
    @Test
    fun aServiceThatNeedsAKey_givesTheEarlierLink() =
        runTest {
            shorten(withKey(ShortenerId.T_LY))
            storedKey = StoredKey.Unreadable

            shorten(withKey(ShortenerId.T_LY)).shouldBeInstanceOf<ShortenResult.Made>().before shouldBe true
            sent.size shouldBe 1
        }
}
