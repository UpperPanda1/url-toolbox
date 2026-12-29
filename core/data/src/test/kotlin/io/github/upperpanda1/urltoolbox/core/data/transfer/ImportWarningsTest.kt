package io.github.upperpanda1.urltoolbox.core.data.transfer

import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttp
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a file may say about links that were kept (data-model.md §6): a warning, and never that all is well. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ImportWarningsTest {
    private val phone by lazy { Phone() }

    @Before
    fun initOkHttp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    @After
    fun close() = phone.db.close()

    private fun file(vararg items: FileItem) =
        LibraryFile(app = APP, version = VERSION, items = items.toList()).encode()

    private fun item(
        content: String,
        kind: String = "SCAN",
    ) = FileItem(kind = kind, content = content, created = "2026-12-01T08:00:00Z")

    private suspend fun verdicts() =
        phone.db
            .items()
            .all()
            .map { it.item.verdict }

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

            phone.import(file) shouldBe Imported(4)

            verdicts() shouldContainExactly listOf("DANGER", "LOOKS_OKAY", "DANGER", "LOOKS_OKAY")
        }

    /** The other phone had asked VirusTotal. */
    @Test
    fun aWarningOfTheFile_alsoReachesALinkThatIsHere_once() =
        runTest {
            val link = "https://www.example.org/a"
            phone.kept.keep(link, Verdict.LOOKS_OKAY)
            val file = file(item(link, "LINK").copy(warning = "CAUTION"), item(link, "LINK").copy(warning = "DANGER"))

            phone.look(file).about.completed shouldBe 1
            phone.import(file) shouldBe Imported(1)
            verdicts().single() shouldBe Verdict.DANGER.name
            phone.import(file) shouldBe Imported(0)

            phone.import(file(item(link, "LINK"))) shouldBe Imported(0)
            verdicts().single() shouldBe Verdict.DANGER.name
        }
}
