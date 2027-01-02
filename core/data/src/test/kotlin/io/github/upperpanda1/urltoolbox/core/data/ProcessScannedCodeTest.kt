package io.github.upperpanda1.urltoolbox.core.data

import android.database.sqlite.SQLiteFullException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Robolectric because, on Android, OkHttp reads the Public Suffix List the engine needs from app assets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ProcessScannedCodeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
    private val settings by lazy {
        SettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { File(folder.root, "s.preferences_pb") }),
        )
    }
    private val saved = mutableListOf<NewScan>()
    private var storageFull = false
    private val library =
        object : LibraryRepository {
            override suspend fun save(scan: NewScan): SavedItem {
                if (storageFull) throw SQLiteFullException()
                saved += scan
                return SavedItem(
                    saved.size.toLong(),
                    ItemKind.SCAN,
                    scan.content,
                    scan.contentType,
                    scan.format,
                    scan.verdict,
                    scan.cleanedUrl,
                    scan.source,
                    1,
                    0,
                    0,
                )
            }

            override suspend fun find(content: String): SavedItem? = found?.takeIf { it.content == content }

            override fun historySize(): Flow<Int> = emptyFlow()

            override suspend fun clearHistory() = 0

            override suspend fun applyRetention(retention: HistoryRetention) = 0
        }
    private var found: SavedItem? = null
    private var enginesBuilt = 0
    private val engine by lazy { UrlEngineFactory.create() }

    private fun process(dispatcherScope: TestScope) =
        ProcessScannedCode(
            ReadCode(
                inspector = {
                    enginesBuilt++
                    engine
                },
                dispatcher = StandardTestDispatcher(dispatcherScope.testScheduler),
            ),
            library = library,
            settings = settings,
        )

    @Before
    fun initOkHttp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    @After
    fun stop() = scope.cancel()

    @Test
    fun aLink_isCheckedOfflineAndSavedWithItsVerdictAndCleanedLink() =
        runTest {
            val outcome =
                process(
                    this,
                )(ScannedCode("https://example.com/page?utm_source=qr", BarcodeFormat.QR_CODE, ItemSource.CAMERA))
            outcome.reading.payload shouldBe Payload.Link("https://example.com/page?utm_source=qr")
            val inspection = outcome.reading.inspection.shouldNotBeNull()
            inspection.cleanedUrl shouldBe "https://example.com/page"
            inspection.verdict shouldBe Verdict.LOOKS_OKAY
            saved.single() shouldBe
                NewScan(
                    content = "https://example.com/page?utm_source=qr",
                    contentType = ContentType.URL,
                    format = BarcodeFormat.QR_CODE,
                    source = ItemSource.CAMERA,
                    verdict = Verdict.LOOKS_OKAY,
                    cleanedUrl = "https://example.com/page",
                )
            outcome.saved.shouldNotBeNull().id shouldBe 1
        }

    @Test
    fun textHoldingALink_isCheckedForThatLink() =
        runTest {
            val outcome =
                process(this)(ScannedCode("Menu: http://example.com/menu", BarcodeFormat.QR_CODE, ItemSource.IMAGE))
            outcome.reading.payload.shouldBeInstanceOf<Payload.Text>()
            outcome.reading.inspection
                .shouldNotBeNull()
                .url shouldBe "http://example.com/menu"
            saved.single().verdict shouldBe outcome.reading.inspection?.verdict
            saved.single().contentType shouldBe ContentType.TEXT
        }

    @Test
    fun textHoldingSeveralLinks_isJudgedByTheMostWorryingOne() =
        runTest {
            val text = "Official: https://www.paypal.com or https://paypa1.com"
            process(this)(ScannedCode(text, BarcodeFormat.QR_CODE, ItemSource.CAMERA))
            saved.single().verdict shouldBe Verdict.DANGER
        }

    @Test
    fun textWithoutALink_hasNoCheck() =
        runTest {
            val outcome = process(this)(ScannedCode("just words", BarcodeFormat.QR_CODE, ItemSource.CAMERA))
            outcome.reading.inspection shouldBe null
            saved.single().verdict shouldBe null
            saved.single().cleanedUrl shouldBe null
        }

    @Test
    fun aWifiCode_isNotChecked_andNeverLoadsTheEngine() =
        runTest {
            val outcome =
                process(this)(ScannedCode("WIFI:S:Home;T:WPA;P:secret;;", BarcodeFormat.QR_CODE, ItemSource.CAMERA))
            outcome.reading.payload.shouldBeInstanceOf<Payload.Wifi>()
            outcome.reading.inspection shouldBe null
            enginesBuilt shouldBe 0
            saved.single().contentType shouldBe ContentType.WIFI
        }

    @Test
    fun aProductCode_keepsItsFormat() =
        runTest {
            val outcome = process(this)(ScannedCode("4006381333931", BarcodeFormat.EAN_13, ItemSource.CAMERA))
            outcome.reading.payload.shouldBeInstanceOf<Payload.Product>()
            saved.single().format shouldBe BarcodeFormat.EAN_13
            saved.single().contentType shouldBe ContentType.PRODUCT
        }

    @Test
    fun savingTurnedOff_stillReadsAndChecks_butSavesNothing() =
        runTest {
            settings.setSaveScans(false)
            val outcome = process(this)(ScannedCode("https://example.com", BarcodeFormat.QR_CODE, ItemSource.CAMERA))
            outcome.reading.inspection.shouldNotBeNull()
            outcome.saved shouldBe null
            saved.shouldBeEmpty()
        }

    @Test
    fun saveButton_savesWhatWasRead() =
        runTest {
            settings.setSaveScans(false)
            val process = process(this)
            val code = ScannedCode("https://example.com/?utm_source=x", BarcodeFormat.QR_CODE, ItemSource.IMAGE)
            val outcome = process(code)

            process.save(code, outcome.reading)?.id shouldBe 1

            saved.single().source shouldBe ItemSource.IMAGE
            saved.single().cleanedUrl shouldBe "https://example.com/"
        }

    @Test
    fun aFullPhone_stillShowsTheResult() =
        runTest {
            storageFull = true
            val outcome = process(this)(ScannedCode("hello", BarcodeFormat.QR_CODE, ItemSource.CAMERA))
            outcome.reading.payload shouldBe Payload.Text("hello")
            outcome.saved shouldBe null
        }

    @Test
    fun whatOnlyStartsLikeALink_isText() =
        runTest {
            for (text in listOf("http://", "https://[bad", "URLTO:hello world")) {
                val outcome = process(this)(ScannedCode(text, BarcodeFormat.QR_CODE, ItemSource.CAMERA))

                outcome.reading shouldBe CodeReading(Payload.Text(text), null)
            }
            saved.map { it.contentType }.distinct() shouldBe listOf(ContentType.TEXT)
        }

    /** J1: whoever reads the Library could make the login codes. */
    @Test
    fun aSecret_isOnlySavedWhenTold() =
        runTest {
            val process = process(this)
            for (text in listOf(KEY, "otpauth-migration://offline?data=abc", "LPA:1\$rsp.example.com\$JQ-1")) {
                val code = ScannedCode(text, BarcodeFormat.QR_CODE, ItemSource.CAMERA)
                val outcome = process(code)
                withClue(text) {
                    outcome.saved shouldBe null
                    saved.shouldBeEmpty()
                }
                process.save(code, outcome.reading).shouldNotBeNull()
                saved.single().content shouldBe text
                saved.clear()
            }
            enginesBuilt shouldBe 0
        }

    /** Saved by a tap before: the sheet must not say "Not saved" and make a second one of it. */
    @Test
    fun aSecretThatIsInTheLibrary_isSaidToBeThere_andNotCountedAgain() =
        runTest {
            val code = ScannedCode(KEY, BarcodeFormat.QR_CODE, ItemSource.CAMERA)
            val process = process(this)
            found = process.save(code, process(code).reading)
            saved.clear()

            process(code).saved shouldBe found
            saved.shouldBeEmpty()
        }

    private companion object {
        const val KEY = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP"
    }
}
