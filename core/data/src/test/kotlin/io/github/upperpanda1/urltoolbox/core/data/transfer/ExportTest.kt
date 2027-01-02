package io.github.upperpanda1.urltoolbox.core.data.transfer

import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.data.NewMadeCode
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.database.TagEntity
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ExportTest {
    private val phone = Phone()

    @After
    fun close() = phone.db.close()

    private suspend fun insert(item: LibraryItemEntity) = phone.db.items().insert(item)

    private fun text(
        content: String,
        type: ContentType = ContentType.TEXT,
    ) = LibraryItemEntity(
        kind = "SCAN",
        content = content,
        contentType = type.name,
        source = "CAMERA",
        createdAt = 0,
        updatedAt = 0,
    )

    /** The library of the file kept in `library-v1.json`, made the way the app makes it. */
    @Test
    fun oneItemOfEachKind_isWrittenAsVersion1HasIt() =
        runTest {
            val wifi = "WIFI:T:WPA;S:Guest;P:made-up;;"
            with(phone) {
                now = Instant.parse("2026-12-01T08:00:00Z")
                val scan = scan(wifi, ContentType.WIFI)
                val work = folder("Work")
                organise.move(setOf(scan), folder("Events", work))
                folder("Empty")
                organise.setLabel(scan, "Office Wi-Fi", LabelColor.BLUE)
                organise.changeTags(setOf(scan), listOf("to read", "unused"), emptySet())
                val unused =
                    db
                        .tags()
                        .all()
                        .first { it.name == "unused" }
                        .id
                organise.changeTags(setOf(scan), emptyList(), setOf(unused))
                scan(wifi, ContentType.WIFI)
                now = Instant.parse("2026-12-20T09:30:00Z")
                scan(wifi, ContentType.WIFI)

                now = Instant.parse("2026-12-02T08:00:00Z")
                val link = "https://www.example.org/a"
                links.save(NewShortLink(ShortenerId.SPOO_ME, "https://spoo.me/x1", link, "x1", Verdict.LOOKS_OKAY))
                now = Instant.parse("2026-12-03T08:00:00Z")
                codes.save(NewMadeCode("https://example.org", ContentType.URL, Verdict.LOOKS_OKAY, QrLook.CANDY))
                now = Instant.parse("2026-12-04T08:00:00Z")
                kept.keep("https://www.example.org/kept", Verdict.LOOKS_OKAY)
                kept.keep("https://www.example.org/careful", Verdict.CAUTION)
                now = Instant.parse("2026-12-27T10:00:00Z")
            }
            val v1 = javaClass.getResource("/library-v1.json")!!.readBytes()
            phone.export().ours() shouldBe v1.ours()
        }

    @Test
    fun whatTheAppWorksOut_isNotInTheFile() =
        runTest {
            insert(
                text("https://example.org/?utm_source=x", ContentType.URL).copy(
                    cleanedUrl = "https://cleaned.example",
                    finalUrl = "https://final.example",
                    verdict = "DANGEROUS",
                ),
            )
            val text = phone.export().decodeToString()
            listOf("cleaned.example", "final.example", "DANGEROUS", "\"URL\"").forEach { text shouldNotContain it }
        }

    /** A new column fails this until someone has decided whether an export needs it. */
    @Test
    fun everyColumn_isInTheFile_orThereIsAReasonWhyNot() {
        val inTheFile =
            "kind content format source title colorLabel folderId scanCount createdAt updatedAt " +
                "provider longUrl alias styleJson"
        // Of a kept link's verdict only a warning is written, so that a file can't call anything safe.
        val workedOut = "contentType cleanedUrl finalUrl verdict"
        val onlyOnThisPhone = "id"
        val nothingWritesIt = "isFavorite note expiresAt"
        LibraryItemEntity::class.java.declaredFields
            .map { it.name }
            .filterNot { it.startsWith("$") }
            .shouldContainExactlyInAnyOrder(
                listOf(inTheFile, workedOut, onlyOnThisPhone, nothingWritesIt).flatMap { it.split(" ") },
            )
    }

    @Test
    fun contents_countEachPasswordOnce_andOpenNetworksNot() =
        runTest {
            phone.transfer.contents() shouldBe LibraryContents(items = 0, passwords = 0)
            val wifi = "WIFI:T:WPA;S:Guest;P:made-up;;"
            phone.scan(wifi, ContentType.WIFI)
            phone.scan("WIFI:T:nopass;S:Open;;", ContentType.WIFI)
            phone.scan("hello")
            phone.codes.save(NewMadeCode(wifi, ContentType.WIFI, null, QrLook.CLASSIC))

            phone.transfer.contents() shouldBe LibraryContents(items = 4, passwords = 1)
            // Also where a phone would join without it: the file has it all the same.
            phone.scan("WIFI:S:No type;P:made-up;;", ContentType.WIFI)
            phone.scan("wifi:t:nopass;p:made-up;s:Lower;;", ContentType.WIFI)
            phone.scan("WIFI:T:nopass;S:a\\;P:b;;", ContentType.WIFI)
            phone.transfer.contents() shouldBe LibraryContents(items = 7, passwords = 3)
            // Two backslashes are one that belongs to the name, and the semicolon ends it.
            phone.scan("WIFI:S:net\\\\;P:made-up;;", ContentType.WIFI)
            phone.scan("WIFI:T:WPA; P:made-up;;", ContentType.WIFI)
            phone.transfer.contents() shouldBe LibraryContents(items = 9, passwords = 5)
        }

    @Test
    fun size_followsTheLibrary() =
        runTest {
            phone.transfer.size.test {
                awaitItem() shouldBe 0
                phone.scan("a")
                awaitItem() shouldBe 1
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun manyItems_allComeAlong_inTheOrderTheyCameIn() =
        runTest {
            repeat(2_500) { insert(text("text $it")) }
            val export = phone.transfer.export().shouldNotBeNull()
            export.items shouldBe 2_500
            export.bytes
                .ours()
                .items
                .map { it.content } shouldBe List(2_500) { "text $it" }
        }

    /** Android hands over at most 2 MB of a row; the app stores nothing near that, but a query can fail. */
    @Test
    fun aLibraryThatCantBeRead_givesNoFile() =
        runTest {
            insert(text("x".repeat(2_100_000)))
            phone.transfer.export() shouldBe null
            phone.transfer.read("""{"app":"url-toolbox","version":1}""".toByteArray()) shouldBe
                FileReading.LibraryUnreadable
        }

    /** Better no file than one that can't be imported again. */
    @Test
    fun moreThanAFileMayHold_givesNoFile() =
        runTest {
            repeat(9) { insert(text("$it" + "x".repeat(1_000_000))) }
            phone.transfer.export() shouldBe null
        }

    @Test
    fun moreNamesThanAFileMayHold_giveNoFile() =
        runTest {
            phone.scan("a")
            repeat(10_001) { phone.db.tags().insert(TagEntity(name = "t$it")) }
            phone.transfer.export() shouldBe null
        }

    /** They go into the file as they are, so the question has to name them. Also those saved as texts by an older app. */
    @Test
    fun contents_countLoginKeysAndEsims() =
        runTest {
            val key = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP"
            phone.scan(key, ContentType.LOGIN_KEY)
            phone.codes.save(NewMadeCode(key, ContentType.LOGIN_KEY, null, QrLook.CLASSIC))
            phone.scan(" OTPAUTH-MIGRATION://offline?data=abc", ContentType.TEXT)
            phone.scan("LPA:1\$rsp.example.com\$JQ-1", ContentType.ESIM)
            phone.scan("what is otpauth://totp/x?secret=abc")
            phone.scan("LPA:1\$")

            phone.transfer.contents() shouldBe LibraryContents(items = 6, passwords = 0, loginKeys = 3)
        }
}
