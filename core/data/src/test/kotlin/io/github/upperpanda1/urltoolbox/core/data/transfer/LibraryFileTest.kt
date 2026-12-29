package io.github.upperpanda1.urltoolbox.core.data.transfer

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** The file itself: what is written comes back, and nothing it holds can break the reading (M3b plan, F7). */
class LibraryFileTest {
    private val item = FileItem(kind = "SCAN", content = "hello", source = "CAMERA", created = "2026-12-01T08:00:00Z")

    private fun file(vararg items: FileItem) = LibraryFile(app = "url-toolbox", version = 1, items = items.toList())

    private fun decode(text: String) = decode(text.toByteArray())

    @Test
    fun theFileOfVersion1_isRead_asItWasWritten() {
        val text = javaClass.getResource("/library-v1.json")!!.readText()
        val file = decode(text).shouldBeInstanceOf<Decoded.Ours>().file

        file.exported shouldBe "2026-12-27T10:00:00Z"
        file.folders shouldBe listOf(listOf("Work"), listOf("Work", "Events"), listOf("Empty"))
        file.tags shouldBe listOf("to read", "unused")
        file.items shouldBe
            listOf(
                FileItem(
                    kind = "SCAN",
                    content = "WIFI:T:WPA;S:Guest;P:made-up;;",
                    format = "QR_CODE",
                    source = "CAMERA",
                    name = "Office Wi-Fi",
                    color = "BLUE",
                    folder = listOf("Work", "Events"),
                    tags = listOf("to read"),
                    scans = 3,
                    created = "2026-12-01T08:00:00Z",
                    last = "2026-12-20T09:30:00Z",
                ),
                FileItem(
                    kind = "SHORT_LINK",
                    content = "https://spoo.me/x1",
                    source = "SHORTENER",
                    created = "2026-12-02T08:00:00Z",
                    last = "2026-12-02T08:00:00Z",
                    service = "SPOO_ME",
                    longUrl = "https://www.example.org/a",
                    ending = "x1",
                ),
                FileItem(
                    kind = "GENERATED",
                    content = "https://example.org",
                    source = "GENERATOR",
                    created = "2026-12-03T08:00:00Z",
                    last = "2026-12-03T08:00:00Z",
                    look = "CANDY",
                ),
                FileItem(
                    kind = "LINK",
                    content = "https://www.example.org/kept",
                    source = "MANUAL",
                    created = "2026-12-04T08:00:00Z",
                    last = "2026-12-04T08:00:00Z",
                ),
                FileItem(
                    kind = "LINK",
                    content = "https://www.example.org/careful",
                    source = "MANUAL",
                    created = "2026-12-04T08:00:00Z",
                    last = "2026-12-04T08:00:00Z",
                    warning = "CAUTION",
                ),
            )
    }

    @Test
    fun written_itIsReadableText_andSaysOnlyWhatThereIs() {
        val text = file(item).encode().decodeToString()

        text shouldContain "\n \"app\": \"url-toolbox\",\n \"version\": 1,\n"
        text shouldContain "\"content\": \"hello\""
        text shouldNotContain "null"
        text shouldNotContain "longUrl"
        decode(text) shouldBe Decoded.Ours(file(item))
    }

    @Test
    fun anyText_comesBackAsItWas_brokenHalvesOfEmojiIncluded() {
        // Lone halves, quotes, backslashes and control characters far more often than chance would have them.
        val odd = listOf('\uD83D', '\uDE00', '"', '\\', '\u0000', '\n', '\u2028', '\uFEFF', 'ক', 'a')
        val texts = arbitrary { rs -> String(CharArray(rs.random.nextInt(1, 12)) { odd.random(rs.random) }) }
        runBlocking {
            checkAll(2_000, texts, texts) { content, name ->
                val given = file(item.copy(content = content, name = name, tags = listOf(name)))
                decode(given.encode()) shouldBe Decoded.Ours(given)
            }
        }
    }

    @Test
    fun whateverBytesCome_thereIsAnAnswer() {
        val whole = file(item, item.copy(folder = listOf("Work"))).encode()
        runBlocking {
            checkAll(2_000, Arb.byteArray(Arb.int(0..200), Arb.byte())) { decode(it) }
            // Our own file with one byte changed is where the odd cases are.
            checkAll(2_000, Arb.int(whole.indices), Arb.byte()) { at, byte ->
                decode(whole.copyOf().also { it[at] = byte })
            }
        }
    }

    @Test
    fun whatIsNotOurs_isSaidToBeNotOurs() {
        val others =
            listOf(
                "",
                "   ",
                "<!doctype html><title>Sign in</title>",
                "[]",
                "42",
                "null",
                "{}",
                """{"version": 1, "items": []}""",
                """{"app": "another-app", "version": 1}""",
                """{"app": {"name": "url-toolbox"}, "version": 1}""",
                """{"app": null}""",
                "%PDF-1.7 url-toolbox",
                "[".repeat(200_000),
                """{"a":""".repeat(200_000),
            )
        others.filter { decode(it) != Decoded.NotOurs }.map { it.take(60) } shouldBe emptyList()
        decode("PK\u0003\u0004".toByteArray() + ByteArray(500) { (it * 31).toByte() }) shouldBe Decoded.NotOurs
    }

    @Test
    fun ours_cutOffOrBroken_isDamaged() {
        val text = file(item).encode().decodeToString()
        val broken =
            listOf(
                text.take(text.length / 2),
                text.dropLast(1),
                "$text}",
                "$text\n$text",
                text.replace("\"hello\"", "hello, world"),
                text.replace("\"hello\"", "\"hello\", \"scans\": \"three\""),
                """{"app": "url-toolbox", "version": 1, "items": "none"}""",
                """{"app" : "url-toolbox", "version": "one"}""",
                """{"app": "url-toolbox"}""",
                """{"app": "url-toolbox", "version": 0}""",
                """{"app": "url-toolbox", "version": 1, "items": [""" + "[".repeat(200_000),
            )
        broken.filter { decode(it) != Decoded.Damaged }.map { it.take(80) } shouldBe emptyList()
    }

    /** Read as if it were fine, "é" in another encoding would become another text, and the item another item. */
    @Test
    fun ours_savedInAnotherEncoding_isDamaged() {
        val text = file(item.copy(content = "café")).encode().decodeToString()
        decode(text.toByteArray(Charsets.ISO_8859_1)) shouldBe Decoded.Damaged
    }

    @Test
    fun aMarkAtTheBeginning_andLineBreaksAtTheEnd_areNoHarm() {
        val bytes = file(item).encode()
        val mark = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

        decode(mark + bytes) shouldBe Decoded.Ours(file(item))
        decode(bytes + "\r\n\r\n".toByteArray()) shouldBe Decoded.Ours(file(item))
    }

    @Test
    fun unknownParts_areSkipped_howeverDeep() {
        val deep = "[".repeat(200_000) + "]".repeat(200_000)
        val file =
            decode("""{"later":$deep,"app":"url-toolbox","version":1,"items":[{"kind":"SCAN","verdict":"SAFE"}]}""")
                .shouldBeInstanceOf<Decoded.Ours>()
                .file
        file.items shouldContain FileItem(kind = "SCAN")
    }

    /** Someone's own change to one entry is no reason to refuse the others. */
    @Test
    fun nothingWhereSomethingBelongs_isAsIfItWereMissing() {
        val file =
            decode(
                """{"app":"url-toolbox","version":1,"tags":null,"folders":null,"items":[
                {"kind":"SCAN","tags":null,"scans":null},{"kind":"SCAN","scans":3000000000}]}""",
            ).shouldBeInstanceOf<Decoded.Ours>().file
        file.items shouldBe listOf(FileItem(kind = "SCAN"), FileItem(kind = "SCAN", scans = 3_000_000_000))
    }

    /** Millions of empty entries take fifty times their size in memory. */
    @Test
    fun aFileOfNothingButEmptyEntries_isTooBig() {
        val file = """{"app":"url-toolbox","version":1,"items":[""" + "{},".repeat(2_000_000) + "{}]}"
        decode(file) shouldBe Decoded.TooBig
    }

    /** A later version may have changed anything but `app` and `version`. */
    @Test
    fun aLaterVersion_isSaidToBeNewer_evenWhenTheRestMakesNoSense() {
        decode("""{"app":"url-toolbox","version":2,"items":[]}""") shouldBe Decoded.Newer
        decode("""{"app":"url-toolbox","version":2,"items":{"scans":"packed"}}""") shouldBe Decoded.Newer
    }

    @Test
    fun over8Megabytes_isTooBig_andRightAtItIsNot() {
        val bytes = file(item).encode()
        val padded = bytes + ByteArray(MAX_FILE_BYTES - bytes.size) { ' '.code.toByte() }

        padded.size shouldBe 8 * 1024 * 1024
        decode(padded) shouldBe Decoded.Ours(file(item))
        decode(padded + ' '.code.toByte()) shouldBe Decoded.TooBig
    }
}
