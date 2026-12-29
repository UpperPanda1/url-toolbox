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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
        kept.keep("https://www.example.org/kept?ref=1", Verdict.LOOKS_OKAY)
        kept.keep("https://www.example.org/traced", Verdict.DANGER)
        kept.keep("mailto:ada@example.org", Verdict.UNKNOWN)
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
            ).shouldContainExactly(8, 8, 0, 0, 0)
            new.everything() shouldBe emptyList()
            new.import(file) shouldBe Imported(8)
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
            val id =
                when (random.nextInt(5)) {
                    0 -> make(content)
                    1 -> keep(content, random)
                    else -> reallyScan(content)
                }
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

    /** Of the same link always the same, as any one phone would have it. */
    private suspend fun Phone.keep(
        content: String,
        random: Random,
    ): Long {
        if (!content.startsWith("https")) return reallyScan(content)
        val verdict = if (content.last() == '3') Verdict.DANGER else Verdict.LOOKS_OKAY
        return kept
            .keep(content, verdict)
            .shouldNotBeNull()
            .id
            .also { if (random.nextBoolean()) reallyScan(content) }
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
                    item("half an emoji \uD83D"),
                )
            val import = new.look(file(*bad.toTypedArray(), item("x".repeat(20_000)), short))

            listOf(import.about.total, import.about.added, import.about.unreadable) shouldContainExactly
                listOf(17, 2, 15)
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
                    item("backwards").copy(last = "2020-01-01T00:00:00Z", scans = Long.MAX_VALUE),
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

    /** Shown as a date, one from the end of time would stop the app. */
    @Test
    fun theDayOfTheExport_isOnlySaidWhenItCanBe() =
        runTest {
            suspend fun day(exported: String) =
                new.look(LibraryFile(APP, VERSION, exported, items = listOf(item("a"))).encode()).about.exported

            day("2026-12-27T09:00:00Z") shouldBe Instant.parse("2026-12-27T09:00:00Z")
            // The other phone's clock is a little ahead.
            day("2026-12-27T10:05:00Z") shouldBe Instant.parse("2026-12-27T10:05:00Z")
            for (odd in listOf(
                "+1000000000-12-31T00:00:00Z",
                "-1000000000-01-01T00:00:00Z",
                "2027-12-27T10:00:00Z",
                "",
            )) {
                day(odd) shouldBe null
            }
        }

    /** The app gives a link out again when its service is asked for the same page (`ShortenLink`). */
    @Test
    fun aShortLink_isOnlyFromAService_onItsHost() =
        runTest {
            val claimed = { link: String, service: String ->
                item(link, "SHORT_LINK").copy(longUrl = LONG, service = service)
            }
            new.import(
                file(
                    claimed("https://is.gd/x", "IS_GD"),
                    claimed("https://is.gd.example/x", "IS_GD"),
                    claimed("https://www.google.com/url?q=https://is.gd/y", "IS_GD"),
                    claimed("https://links.example/x", "SMARTLNKS"),
                ),
            )
            new.db
                .items()
                .all()
                .map { it.item.provider } shouldContainExactly listOf("IS_GD", null, null, "SMARTLNKS")
            new.links.find(ShortenerId.IS_GD, LONG)?.content shouldBe "https://is.gd/x"
        }

    /** The app judges a link inside a text only when it was scanned. */
    @Test
    fun aMadeTextWithALinkInIt_comesBackWithoutAVerdict() =
        runTest {
            val text = "Look: http://paypal.com@login.example"
            old.codes.save(NewMadeCode(text, ContentType.TEXT, null, QrLook.CLASSIC))
            old.reallyScan(text)
            new.import(old.export())
            new.everything() shouldBe old.everything()
        }

    /** Nothing but folders and tags is worth a question, too, and is never called "here already". */
    @Test
    fun foldersAndTagsAlone_comeIn() =
        runTest {
            old.scan("a")
            new.scan("a")
            old.folder("Events", old.folder("Holiday"))
            val a = old.scan("a")
            old.organise.changeTags(setOf(a), listOf("unused"), emptySet())
            old.organise.changeTags(
                setOf(a),
                emptyList(),
                setOf(
                    old.db
                        .tags()
                        .all()
                        .single()
                        .id,
                ),
            )
            val import = new.look(old.export())

            with(import.about) { listOf(added, completed, names) shouldContainExactly listOf(0, 0, 3) }
            import.import() shouldBe Imported(0)
            new.db
                .folders()
                .all()
                .map { it.name } shouldContainExactly listOf("Holiday", "Events")
            new.db
                .tags()
                .all()
                .map { it.name } shouldContainExactly listOf("unused")
            new.look(old.export()).about.names shouldBe 0
        }

    /** Also those that only an item names, and the folder that a folder is in. */
    @Test
    fun everyNewFolderAndTag_isCounted() =
        runTest {
            val item = item("a").copy(folder = listOf("Work", "Events"), tags = listOf("x", "X"))
            new.look(file(item)).about.names shouldBe 3
        }

    @Test
    fun moreNamesThanAnyoneMakes_areTooMany() =
        runTest {
            val tags = LibraryFile(APP, VERSION, tags = List(10_001) { "t$it" }, items = listOf(item("a")))
            new.transfer.read(tags.encode()) shouldBe FileReading.TooBig
            // Also when they are all the same: each one is work.
            new.transfer.read(tags.copy(tags = List(10_001) { "t" }).encode()) shouldBe FileReading.TooBig
            val many = item("a").copy(tags = List(5_000) { "t$it" })
            new.look(file(many)).about.names shouldBe 1_000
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

    /** A warning may come from a trace long ago. Good news may not: this phone looks for itself. */
    @Test
    fun aKeptLink_keepsTheFilesWarning_butNotItsPraise() =
        runTest {
            val phishing = "https://paypal.com@login.example"
            val fine = "https://www.example.org/"
            val file =
                file(
                    item(fine + "traced", "LINK").copy(warning = "DANGER"),
                    item(fine + "odd", "LINK").copy(warning = "GRUESOME"),
                    item(phishing, "LINK").copy(warning = "LOOKS_OKAY"),
                    item(fine + "scan").copy(warning = "DANGER"),
                )

            new.import(file) shouldBe Imported(4)

            new.db
                .items()
                .all()
                .map { it.item.verdict } shouldContainExactly listOf("DANGER", "LOOKS_OKAY", "DANGER", "LOOKS_OKAY")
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

    /** It wasn't checked at the first look, because the one that was here would have kept its own links. */
    @Test
    fun aShortLinkThatWentMeanwhile_isCheckedBeforeItComesIn() =
        runTest {
            val saved = { link: String -> NewShortLink(ShortenerId.IS_GD, link, LONG, null, null) }
            val ids = listOf("https://is.gd/x", "https://is.gd/y").map { new.links.save(saved(it)).id }
            val bad = item("https://is.gd/x", "SHORT_LINK").copy(longUrl = "javascript:alert(1)", tags = listOf("t"))
            val import = new.look(file(bad, bad.copy(content = "https://is.gd/y", longUrl = LONG)))
            import.about.completed shouldBe 2
            ids.forEach { new.db.items().delete(it) }

            import.import() shouldBe Imported(1)
            new.only().content shouldBe "https://is.gd/y"
        }

    @Test
    fun theLongestTheAppSaves_comesBack() =
        runTest {
            val longest = "https://example.org/" + "x".repeat(8_192 - 20)
            old.reallyScan(longest)
            old.reallyScan("7".repeat(7_089))
            old.reallyScan("ক".repeat(984))
            old.links.save(NewShortLink(ShortenerId.IS_GD, "https://is.gd/" + "x".repeat(186), longest, "x", null))
            // Nine characters for each letter that was typed.
            val escaped = "https://example.org/" + "%E0%A6%95".repeat(1_500)
            old.links.save(NewShortLink(ShortenerId.SPOO_ME, "https://spoo.me/x", escaped, null, Verdict.LOOKS_OKAY))

            val import = new.look(old.export())
            listOf(import.about.total, import.about.added, import.about.unreadable) shouldContainExactly listOf(5, 5, 0)
            import.import() shouldBe Imported(5)
            with(
                new.db
                    .items()
                    .all()
                    .last()
                    .item,
            ) { listOf(contentType, verdict) shouldBe listOf("URL", "LOOKS_OKAY") }
        }

    /** The place is full: the library is as it was, folders and tags included. */
    @Test
    fun onAFullPhone_nothingChanges() =
        runTest {
            old.fill()
            new.scan("here")
            val before = new.everything()
            repeat(300) { old.scan("text $it") }
            val import = new.look(old.export())
            // SQLite's own limit: the disk is full in the middle of it.
            new.db.useWriterConnection { it.executeSQL("PRAGMA max_page_count = 1") }

            import.import().shouldBeNull()
            new.everything() shouldBe before
        }

    @Test
    fun cancelledHalfWay_nothingChanges() =
        runBlocking<Unit> {
            new.scan("here")
            val before = new.everything()
            val import = new.look(file(*Array(2_000) { item("text $it").copy(folder = listOf("f$it")) }))
            var folders = 0
            lateinit var job: Job
            // Folders are dated, so this is called once for each, between the items.
            new.onClock = { if (++folders == 1_000) job.cancel() }
            job = launch(Dispatchers.Default, CoroutineStart.LAZY) { import.import() }
            job.join()

            job.isCancelled shouldBe true
            (folders in 1_000..1_999) shouldBe true
            new.onClock = {}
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

            // The same text again and again, each time with another tag and a name made of accents.
            val accents = "\u0301\u0316".repeat(10)
            val same = { count: Int -> file(*Array(count) { item("a").copy(tags = listOf("t$it"), name = accents) }) }
            val few = measureNanoTime { phone().import(same(900)) }
            val many = measureNanoTime { phone().import(same(9_000)) }
            many shouldBeLessThan few * 30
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
