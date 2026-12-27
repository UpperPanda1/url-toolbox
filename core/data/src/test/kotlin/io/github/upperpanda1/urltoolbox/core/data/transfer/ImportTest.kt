package io.github.upperpanda1.urltoolbox.core.data.transfer

import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.NewMadeCode
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttp
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import kotlin.random.Random
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ImportTest {
    private val phones = mutableListOf<Phone>()
    private val old = phone()
    private val new = phone()

    private fun phone() = Phone().also { phones += it }

    /** On Android, OkHttp reads the Public Suffix List the engine needs from app assets. */
    @Before
    fun initOkHttp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    @After
    fun close() = phones.forEach { it.db.close() }

    private fun file(vararg items: FileItem) =
        LibraryFile(app = APP, version = VERSION, items = items.toList()).encode()

    private fun item(
        content: String,
        kind: String = "SCAN",
    ) = FileItem(kind = kind, content = content, created = "2026-12-01T08:00:00Z")

    private suspend fun Phone.only(): LibraryItemEntity =
        db
            .items()
            .all()
            .single()
            .item

    /** One of each kind with everything it can have, and what only a folder or a tag brings. */
    private suspend fun Phone.fill() {
        now = Instant.parse("2026-12-01T08:00:00Z")
        val scan = reallyScan("https://www.example.org/a?utm_source=x&id=1")
        reallyScan("https://www.example.org/a?utm_source=x&id=1")
        reallyScan("WIFI:T:WPA;S:Guest;P:made-up;;")
        reallyScan("4006381333931", BarcodeFormat.EAN_13)
        now = Instant.parse("2026-12-02T08:00:00Z")
        val link = links.save(NewShortLink(ShortenerId.IS_GD, "https://is.gd/x1", LONG, null, Verdict.LOOKS_OKAY)).id
        now = Instant.parse("2026-12-03T08:00:00Z")
        val code = NewMadeCode("https://example.org", ContentType.URL, Verdict.LOOKS_OKAY, QrLook.TILES)
        val made = codes.save(code).shouldNotBeNull().id
        val work = folder("Work")
        organise.move(setOf(scan, made), folder("Events", work))
        organise.move(setOf(link), work)
        folder("Empty")
        organise.setLabel(scan, "রাতের খাবার", LabelColor.TEAL)
        organise.setLabel(made, "", LabelColor.PINK)
        organise.changeTags(setOf(scan, link), listOf("to read", "work"), emptySet())
        now = Instant.parse("2026-12-27T10:00:00Z")
    }

    @Test
    fun onAnEmptyPhone_everythingIsAsItWas() =
        runTest {
            old.fill()
            val file = old.export()
            val import = new.look(file)

            import.about.exported shouldBe Instant.parse("2026-12-27T10:00:00Z")
            listOf(
                import.about.total,
                import.about.added,
                import.about.completed,
                import.about.expired,
                import.about.unreadable,
            ).shouldContainExactly(5, 5, 0, 0, 0)
            new.everything() shouldBe emptyList()
            new.import(file) shouldBe Imported(5)
            new.everything() shouldBe old.everything()
        }

    @Test
    fun theSameFileAgain_changesNothing() =
        runTest {
            old.fill()
            val before = old.everything()
            val import = old.look(old.export())

            import.about.added shouldBe 0
            import.about.completed shouldBe 0
            import.import() shouldBe Imported(0)
            old.everything() shouldBe before
        }

    /** What differs is only what may: where both have a name, a colour or a folder, the phone's own stays. */
    @Test
    fun randomLibraries_twiceIsOnce_andTheOrderOfTwoFilesMakesNoDifferenceToWhatIsThere() =
        runTest {
            repeat(12) { seed ->
                val a = phone().apply { fillAtRandom(Random(seed)) }
                val b = phone().apply { fillAtRandom(Random(seed + 1_000)) }
                val (fileA, fileB) = a.export() to b.export()

                val before = a.everything()
                a.import(fileA) shouldBe Imported(0)
                a.everything() shouldBe before

                val ab = phone().apply { import(fileA) }
                val once = ab.everything().also { it shouldBe before }
                ab.import(fileB)
                val both = ab.everything()
                ab.import(fileB) shouldBe Imported(0)
                ab.import(fileA) shouldBe Imported(0)
                ab.everything() shouldBe both
                once.filter { it.startsWith("tag") || it.startsWith("folder") }.forEach { both shouldContain it }

                val ba = phone().apply { listOf(fileB, fileA).forEach { import(it) } }
                ba.withoutChoices() shouldBe ab.withoutChoices()
            }
        }

    private suspend fun Phone.fillAtRandom(random: Random) {
        val tags = listOf("work", "home", "লিংক")
        val folders = listOf("Work", "Home").map { folder(it) }
        val inside = folder("Events", folders.random(random))
        now = Instant.parse("2026-11-01T08:00:00Z")
        repeat(random.nextInt(1, 12)) {
            now = now.plusSeconds(random.nextLong(300_000))
            val content = listOf("https://example.org/", "text ", "tel:").random(random) + random.nextInt(6)
            val id = if (random.nextInt(4) == 0) make(content) else reallyScan(content)
            if (random.nextBoolean()) organise.setLabel(id, "name ${random.nextInt(3)}", null)
            if (random.nextBoolean()) organise.move(setOf(id), (folders + inside).random(random))
            organise.changeTags(setOf(id), tags.filter { random.nextInt(3) == 0 }, emptySet())
        }
        now = Instant.parse("2026-12-27T10:00:00Z")
    }

    private suspend fun Phone.make(content: String): Long {
        val type = if (content.startsWith("tel")) ContentType.PHONE else ContentType.TEXT
        val isLink = content.startsWith("https")
        val code =
            NewMadeCode(
                content,
                if (isLink) ContentType.URL else type,
                if (isLink) Verdict.LOOKS_OKAY else null,
                QrLook.CANDY,
            )
        return codes.save(code).shouldNotBeNull().id
    }

    /** What the order of two files must not change. */
    private suspend fun Phone.withoutChoices(): List<String> =
        db
            .items()
            .all()
            .map { (item, folder, tags) ->
                with(item) {
                    "$kind $content $contentType $verdict $scanCount $createdAt $updatedAt ${title != null} " +
                        "${folder != null} ${tags.map { it.name }.sorted()}"
                }
            }.sorted()

    @Test
    fun whatIsHere_staysAsItIs_andOnlyGetsWhatItLacks() =
        runTest {
            val named = new.scan("named")
            new.organise.setLabel(named, "Mine", LabelColor.PINK)
            new.organise.move(setOf(named), new.folder("work"))
            new.organise.changeTags(setOf(named), listOf("Mine"), emptySet())
            new.scan("bare")
            new.scan("bare")
            val complete = new.scan("complete already")
            new.organise.changeTags(setOf(complete), listOf("Mine"), emptySet())
            val given =
                item("").copy(
                    name = "File",
                    color = "BLUE",
                    folder = listOf("WORK", "Events"),
                    tags = listOf("mine", "File"),
                )
            val import =
                new.look(
                    file(
                        given.copy(content = "named", scans = 9),
                        given.copy(content = "bare"),
                        item("complete already").copy(tags = listOf("MINE"), scans = 2),
                    ),
                )

            listOf(import.about.total, import.about.added, import.about.completed) shouldContainExactly listOf(3, 0, 2)
            import.import() shouldBe Imported(2)

            val items =
                new.db
                    .items()
                    .all()
                    .associateBy { it.item.content }
            with(items.getValue("named")) {
                item.title shouldBe "Mine"
                item.colorLabel shouldBe "PINK"
                item.scanCount shouldBe 9
                item.createdAt shouldBe Instant.parse("2026-12-01T08:00:00Z").toEpochMilli()
                item.updatedAt shouldBe new.now.toEpochMilli()
                folder?.name shouldBe "work"
                tags.map { it.name }.sorted() shouldContainExactly listOf("File", "Mine")
            }
            with(items.getValue("bare")) {
                item.title shouldBe "File"
                item.colorLabel shouldBe "BLUE"
                item.scanCount shouldBe 2
                item.verdict.shouldBeNull()
                folder?.name shouldBe "Events"
            }
            // "WORK" in the file is the "work" that is here, "mine" the "Mine".
            new.db
                .folders()
                .all()
                .map { it.name } shouldContainExactly listOf("work", "Events")
            new.db
                .tags()
                .all()
                .map { it.name } shouldContainExactly listOf("Mine", "File")
        }

    @Test
    fun namesOfTheFile_goByTheRulesOfTheApp() =
        runTest {
            val folder = listOf(" Über\n", "a\u202Eb", "third level")
            new.import(
                LibraryFile(
                    app = APP,
                    version = VERSION,
                    folders = listOf(emptyList(), listOf(" "), listOf("", "lost"), listOf("Same")),
                    tags = listOf("Same", " ", "x".repeat(60)),
                    items =
                        listOf(
                            item("a").copy(folder = folder, name = " \u0000 "),
                            item(
                                "b",
                            ).copy(folder = listOf("ÜBER", "AB"), name = "  two\nlines ", tags = listOf("same")),
                        ),
                ).encode(),
            )

            val folders = new.db.folders().all()
            folders.map { it.name } shouldContainExactly listOf("lost", "Same", "Über", "ab")
            val items = new.db.items().all()
            items.map { it.folder?.name } shouldContainExactly listOf("ab", "ab")
            items.map { it.item.title } shouldContainExactly listOf(null, "two lines")
            new.db
                .tags()
                .all()
                .map { it.name } shouldContainExactly listOf("Same", "x".repeat(40))
        }

    @Test
    fun whatCantBeRead_isLeftOut_andCounted() =
        runTest {
            val short = item("https://is.gd/x", "SHORT_LINK").copy(longUrl = LONG)
            val bad =
                listOf(
                    item("no kind").copy(kind = null),
                    item("of a later version").copy(kind = "NOTE"),
                    item("no text").copy(content = null),
                    item(""),
                    item("x".repeat(20_001)),
                    item("no day").copy(created = null),
                    item("an odd day").copy(created = "yesterday"),
                    short.copy(longUrl = null),
                    short.copy(longUrl = "javascript:alert(1)"),
                    short.copy(longUrl = "https://example.org/" + "x".repeat(20_000)),
                    short.copy(content = "javascript:alert(1)"),
                    short.copy(content = "URLTO:javascript:alert(1)"),
                    short.copy(content = "https://"),
                    short.copy(content = "intent://scan"),
                )
            val import = new.look(file(*bad.toTypedArray(), item("x".repeat(20_000)), short))

            listOf(import.about.total, import.about.added, import.about.unreadable) shouldContainExactly
                listOf(16, 2, 14)
            import.import() shouldBe Imported(2)
            new.db
                .items()
                .all()
                .map { it.item.content.length } shouldContainExactly listOf(20_000, 15)
        }

    @Test
    fun oddValues_becomeTheNearestSensibleOne() =
        runTest {
            val now = new.now.toEpochMilli()
            new.import(
                file(
                    item("future").copy(created = "9999-12-31T00:00:00Z", last = "+1000000000-12-31T00:00:00Z"),
                    item("past").copy(created = "-1000000000-01-01T00:00:00Z", scans = -5),
                    item("backwards").copy(last = "2020-01-01T00:00:00Z", scans = Int.MAX_VALUE),
                    item("names").copy(source = "LATER", color = "LATER", format = "LATER"),
                    item(
                        "made",
                        "GENERATED",
                    ).copy(look = "LATER", format = "EAN_13", service = "IS_GD", longUrl = LONG),
                    item("https://is.gd/x", "SHORT_LINK").copy(longUrl = LONG, service = "LATER", look = "CANDY"),
                ),
            )
            val items =
                new.db
                    .items()
                    .all()
                    .map { it.item }
                    .associateBy { it.content }

            items.getValue("future").let { it.createdAt to it.updatedAt } shouldBe (now to now)
            with(
                items.getValue("past"),
            ) { listOf(createdAt, updatedAt, scanCount.toLong()) shouldBe listOf(0L, 0L, 1L) }
            with(items.getValue("backwards")) {
                updatedAt shouldBe createdAt
                scanCount shouldBe 1_000_000
            }
            with(items.getValue("names")) { listOf(source, colorLabel, format) shouldBe listOf("MANUAL", null, null) }
            with(items.getValue("made")) {
                listOf(format, provider, longUrl) shouldBe listOf("QR_CODE", null, null)
                styleJson shouldBe """{"look":"CLASSIC"}"""
            }
            with(items.getValue("https://is.gd/x")) { listOf(provider, styleJson) shouldBe listOf(null, null) }
        }

    /** A file can't call a link safe: the row's warning comes from this phone's own check. */
    @Test
    fun aPhishingLink_hasItsWarning_whateverTheFileSays() =
        runTest {
            val phishing = "https://paypal.com@login.example"
            val lying =
                """{"app":"url-toolbox","version":1,"items":[
                {"kind":"SCAN","content":"$phishing","verdict":"LOOKS_OKAY","created":"2026-12-01T08:00:00Z"},
                {"kind":"SHORT_LINK","content":"https://is.gd/x","longUrl":"$phishing","verdict":"LOOKS_OKAY",
                "created":"2026-12-01T08:00:00Z"}]}"""
            new.import(lying.toByteArray())
            old.reallyScan(phishing)

            val expected = old.only().verdict
            expected shouldBe Verdict.DANGER.name
            new.db
                .items()
                .all()
                .map { it.item.verdict } shouldContainExactly listOf(expected, expected)
        }

    @Test
    fun twiceInTheFile_isOneItem() =
        runTest {
            val import =
                new.look(
                    file(
                        item("a").copy(scans = 2, tags = listOf("x"), created = "2026-12-05T08:00:00Z"),
                        item("a").copy(scans = 3, tags = listOf("X", "y"), name = "Name", folder = listOf("F")),
                        item("a", "GENERATED"),
                    ),
                )
            listOf(import.about.total, import.about.added, import.about.unreadable) shouldContainExactly listOf(3, 2, 0)
            import.import() shouldBe Imported(2)

            val (scan, folder, tags) =
                new.db
                    .items()
                    .all()
                    .first()
            scan.title shouldBe "Name"
            scan.scanCount shouldBe 3
            scan.createdAt shouldBe Instant.parse("2026-12-01T08:00:00Z").toEpochMilli()
            folder?.name shouldBe "F"
            tags.map { it.name } shouldContainExactly listOf("x", "y")
        }

    @Test
    fun oldScans_areLeftOut_whenThisPhoneWouldDeleteThemAtItsNextStart() =
        runTest {
            new.retention = HistoryRetention.DAYS_30
            val cutoff = new.now.minus(Duration.ofDays(30))
            val dated = { content: String, last: Instant ->
                item(content).copy(created = "2026-01-01T08:00:00Z", last = last.toString())
            }
            new.now = cutoff.minusMillis(1)
            new.scan("old and here")
            new.now = cutoff.plus(Duration.ofDays(30))
            val import =
                new.look(
                    file(
                        dated("too old", cutoff.minusMillis(1)),
                        dated("just in time", cutoff),
                        dated("tagged", Instant.EPOCH).copy(tags = listOf("x")),
                        dated("named", Instant.EPOCH).copy(name = "x"),
                        dated("coloured", Instant.EPOCH).copy(color = "BLUE"),
                        dated("in a folder", Instant.EPOCH).copy(folder = listOf("x")),
                        dated("made", Instant.EPOCH).copy(kind = "GENERATED"),
                        dated("old and here", Instant.EPOCH).copy(name = "x"),
                    ),
                )

            listOf(import.about.added, import.about.completed, import.about.expired) shouldContainExactly
                listOf(6, 1, 1)
            import.about.keptDays shouldBe 30
            import.import() shouldBe Imported(7)
            new.library.applyRetention(HistoryRetention.DAYS_30) shouldBe 0
            new.db
                .items()
                .all()
                .map { it.item.content } shouldNotContain "too old"
        }

    /** Between the question and the answer a scan may come in or go. */
    @Test
    fun whatHappenedSinceTheFirstLook_counts() =
        runTest {
            val here = new.scan("https://www.example.org/?utm_source=x")
            val import = new.look(file(item("https://www.example.org/?utm_source=x"), item("b")))
            import.about.added shouldBe 1
            new.db.items().delete(here)
            new.scan("b")

            import.import() shouldBe Imported(1)
            val items =
                new.db
                    .items()
                    .all()
                    .map { it.item }
            items.map { it.content }.sorted() shouldContainExactly listOf("b", "https://www.example.org/?utm_source=x")
            // The one that is new only now was still checked.
            items.first { it.content != "b" }.cleanedUrl shouldBe "https://www.example.org/"
        }

    @Test
    fun theLongestTheAppSaves_comesBack() =
        runTest {
            val longest = "https://example.org/" + "x".repeat(8_192 - 20)
            old.reallyScan(longest)
            old.reallyScan("7".repeat(7_089))
            old.reallyScan("ক".repeat(984))
            old.links.save(NewShortLink(ShortenerId.IS_GD, "https://is.gd/" + "x".repeat(186), longest, "x", null))

            val import = new.look(old.export())
            listOf(import.about.total, import.about.added, import.about.unreadable) shouldContainExactly listOf(4, 4, 0)
        }

    /** The place is full: the library is as it was, folders and tags included. */
    @Test
    fun onAFullPhone_nothingChanges() =
        runTest {
            old.fill()
            new.scan("here")
            val before = new.everything()
            val import = new.look(old.export())
            new.db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full BEFORE INSERT ON LibraryItem WHEN NEW.kind = 'GENERATED' " +
                        "BEGIN SELECT RAISE(ABORT, 'full'); END",
                )
            }

            import.import().shouldBeNull()
            new.everything() shouldBe before
        }

    @Test
    fun cancelledHalfWay_nothingChanges() =
        runBlocking<Unit> {
            new.scan("here")
            val before = new.everything()
            val import = new.look(file(*Array(20_000) { item("text $it").copy(tags = listOf("t${it % 50}")) }))
            var isDone = false
            val job =
                launch(Dispatchers.Default) {
                    import.import()
                    isDone = true
                }
            delay(150)
            job.cancelAndJoin()

            isDone shouldBe false
            new.everything() shouldBe before
        }

    /** Only against something that grows faster than the file; the numbers mean nothing for a phone. */
    @Test
    fun tenTimesTheItems_takeAboutTenTimesAsLong() =
        runBlocking<Unit> {
            val several = { count: Int ->
                file(*Array(count) { item("text $it").copy(folder = listOf("f$it"), tags = listOf("t$it")) })
            }
            phone().import(several(500))
            val small = measureNanoTime { phone().import(several(500)) }
            val large = measureNanoTime { phone().import(several(5_000)) }
            large shouldBeLessThan small * 30
        }

    @Test
    fun whatIsNoExport_isSaidAsWhatItIs() =
        runTest {
            new.transfer.read("hello".toByteArray()) shouldBe FileReading.NotOurs
            new.transfer.read(file(item("a")).copyOf(60)) shouldBe FileReading.Damaged
            new.transfer.read("""{"app":"url-toolbox","version":2}""".toByteArray()) shouldBe FileReading.Newer
            new.transfer.read(ByteArray(MAX_FILE_BYTES + 1)) shouldBe FileReading.TooBig
        }

    private companion object {
        const val LONG = "https://www.example.org/a"
    }
}
