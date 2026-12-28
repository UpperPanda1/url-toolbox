package io.github.upperpanda1.urltoolbox.feature.scanner

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.barcode.DecodedBarcode
import io.github.upperpanda1.urltoolbox.core.data.ProcessScannedCode
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ScanViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val main = StandardTestDispatcher()
    private val storeScope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
    private val settings by lazy {
        SettingsRepository(
            PreferenceDataStoreFactory.create(scope = storeScope, produceFile = {
                folder.root.resolve("s.preferences_pb")
            }),
        )
    }
    private val library = FakeLibrary()
    private var pictures = PictureReader { null }
    private val shared = PendingPicture()

    @Before
    fun setUp() {
        OkHttp.initialize(ApplicationProvider.getApplicationContext())
        Dispatchers.setMain(main)
    }

    @After
    fun tearDown() {
        storeScope.cancel()
        Dispatchers.resetMain()
    }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()): ScanViewModel {
        val engine by lazy { UrlEngineFactory.create() }
        val read = ReadCode({ engine }, main)
        return ScanViewModel(
            ProcessScannedCode(read, library, settings),
            read,
            library,
            { pictures.read(it) },
            shared,
            main,
            savedState,
        )
    }

    private fun qr(text: String) = DecodedBarcode(text, BarcodeFormat.QR_CODE, isBinary = false)

    private val ScanViewModel.sheet get() = uiState.value.sheet

    private val ScanViewModel.result get() = sheet.shouldBeInstanceOf<ScanSheet.Result>()

    /** The camera sees [text], and the frame's animation runs to its end. */
    private fun ScanViewModel.scan(
        text: String,
        now: Long,
    ) {
        onFrame(qr(text), now)
        onEvent(ScanEvent.SnapFinished)
        main.scheduler.runCurrent()
    }

    @Test
    fun aRouterCode_opensItsCard_andIsSavedOnce() =
        runTest(main) {
            val vm = viewModel()

            vm.scan("WIFI:S:Home;T:WPA;P:12345678;;", now = 0)

            vm.result.outcome.reading.payload
                .shouldBeInstanceOf<Payload.Wifi>()
            vm.result.outcome.saved
                .shouldNotBeNull()
                .scanCount shouldBe 1
            library.items.single().source shouldBe ItemSource.CAMERA
        }

    @Test
    fun aTrackedLink_isCheckedAndCleaned() =
        runTest(main) {
            val vm = viewModel()

            vm.scan("http://shop.example.com/menu?utm_source=poster", now = 0)

            val inspection =
                vm.result.outcome.reading.inspection
                    .shouldNotBeNull()
            inspection.verdict shouldBe Verdict.CAUTION
            inspection.cleanedUrl shouldBe "http://shop.example.com/menu"
        }

    /** The result waits for the frame to snap shut, however fast the reading was. */
    @Test
    fun result_showsWhenTheAnimationIsOver() =
        runTest(main) {
            val vm = viewModel()

            vm.onFrame(qr("hello"), now = 0)
            runCurrent()
            vm.uiState.value.found shouldBe true
            vm.sheet.shouldBeNull()

            vm.onEvent(ScanEvent.SnapFinished)
            runCurrent()
            vm.uiState.value.found shouldBe false
            vm.result.code.text shouldBe "hello"
        }

    @Test
    fun framesWhileAResultIsComing_areIgnored() =
        runTest(main) {
            val vm = viewModel()

            vm.onFrame(qr("first"), now = 0)
            vm.onFrame(qr("second"), now = 100)
            vm.onEvent(ScanEvent.SnapFinished)
            runCurrent()
            vm.onFrame(qr("third"), now = 200)
            runCurrent()

            vm.result.code.text shouldBe "first"
            library.items.map { it.content } shouldBe listOf("first")
        }

    /** The bug this guards against: close the result, and it opens again because the code is still there. */
    @Test
    fun closingAResult_withTheCodeStillInView_staysClosed_andSaysWhy() =
        runTest(main) {
            val vm = viewModel()
            vm.scan("hello", now = 0)
            vm.onEvent(ScanEvent.SheetClosed)

            // Someone read the result for a minute, and the camera took two seconds to start again.
            vm.scan("hello", now = 62_000)
            vm.sheet.shouldBeNull()
            vm.uiState.value.sameCodeInView shouldBe true
            library.items.single().scanCount shouldBe 1

            // Pointing away ends the note, and then the code counts again.
            vm.onFrame(null, now = 62_500)
            vm.uiState.value.sameCodeInView shouldBe true
            vm.onFrame(null, now = 63_600)
            vm.uiState.value.sameCodeInView shouldBe false
            vm.scan("hello", now = 63_700)
            vm.result.outcome.saved
                .shouldNotBeNull()
                .scanCount shouldBe 2
        }

    @Test
    fun savingOff_offersASaveButton_thatSavesOnce() =
        runTest(main) {
            settings.setSaveScans(false)
            val vm = viewModel()
            vm.scan("hello", now = 0)
            vm.result.outcome.saved
                .shouldBeNull()

            vm.onEvent(ScanEvent.Save)
            vm.onEvent(ScanEvent.Save)
            runCurrent()
            vm.onEvent(ScanEvent.Save)
            runCurrent()

            vm.result.outcome.saved
                .shouldNotBeNull()
                .scanCount shouldBe 1
        }

    @Test
    fun pictureWithOneCode_opensItAtOnce() =
        runTest(main) {
            pictures = PictureReader { listOf(qr("hello")) }
            val vm = viewModel()

            vm.onEvent(ScanEvent.PicturePicked(Uri.EMPTY))
            runCurrent()

            vm.result.code.source shouldBe ItemSource.IMAGE
        }

    @Test
    fun pictureWithThreeCodes_asksWhich_savesOnlyThatOne_andCanGoBack() =
        runTest(main) {
            pictures = PictureReader { listOf(qr("https://example.org"), qr("WIFI:S:Cafe;;"), qr("tel:123")) }
            val vm = viewModel()

            vm.onEvent(ScanEvent.PicturePicked(Uri.EMPTY))
            runCurrent()
            val choice = vm.sheet.shouldBeInstanceOf<ScanSheet.Choice>()
            choice.codes.size shouldBe 3
            library.items.size shouldBe 0

            vm.onEvent(ScanEvent.CodePicked(choice.codes[1]))
            runCurrent()
            vm.result.code.text shouldBe "WIFI:S:Cafe;;"
            library.items.map { it.content } shouldBe listOf("WIFI:S:Cafe;;")

            vm.onEvent(ScanEvent.ShowOthers)
            vm.sheet shouldBe choice

            // Looking at the same one again is not another scan.
            vm.onEvent(ScanEvent.CodePicked(choice.codes[1]))
            runCurrent()
            vm.result.outcome.saved
                .shouldNotBeNull()
                .scanCount shouldBe 1
            library.items.single().scanCount shouldBe 1
        }

    /** Tap Save and swipe the sheet away in one movement. */
    @Test
    fun save_isNotStoppedByClosingTheSheet() =
        runTest(main) {
            settings.setSaveScans(false)
            val vm = viewModel()
            vm.scan("hello", now = 0)

            vm.onEvent(ScanEvent.Save)
            vm.onEvent(ScanEvent.SheetClosed)
            runCurrent()

            library.items.single().content shouldBe "hello"
            vm.sheet.shouldBeNull()
        }

    /** From the share sheet, before the screen was there and while a result is open. */
    @Test
    fun sharedPicture_isReadOnce_andTakesThePlaceOfWhatWasOpen() =
        runTest(main) {
            var read = 0
            pictures =
                PictureReader {
                    read++
                    listOf(qr("shared ${it.lastPathSegment}"))
                }
            shared.offer(Uri.parse("content://photos/1"))
            val vm = viewModel()
            runCurrent()
            vm.result.code.text shouldBe "shared 1"
            vm.result.code.source shouldBe ItemSource.IMAGE

            shared.offer(Uri.parse("content://photos/2"))
            runCurrent()
            vm.result.code.text shouldBe "shared 2"

            // Another window's Scan screen, or this one after a rotation, finds nothing left to read.
            viewModel()
            runCurrent()
            read shouldBe 2
        }

    @Test
    fun sharedPicture_thatWontOpen_closesTheOldResult_soTheMessageIsSeen() =
        runTest(main) {
            val vm = viewModel()
            runCurrent()
            vm.scan("hello", now = 0)

            shared.offer(Uri.parse("content://photos/1"))
            runCurrent()

            vm.sheet.shouldBeNull()
            vm.uiState.value.message shouldBe ScanMessage.PictureUnreadable
        }

    @Test
    fun noAppToPickAPictureWith_isSaid() =
        runTest(main) {
            val vm = viewModel()

            vm.onEvent(ScanEvent.NoPictureApp)

            vm.uiState.value.message shouldBe ScanMessage.NoPictureApp
        }

    @Test
    fun pictureWithoutACode_andOneThatWontOpen_sayDifferentThings() =
        runTest(main) {
            val vm = viewModel()

            vm.onEvent(ScanEvent.PicturePicked(Uri.EMPTY))
            runCurrent()
            vm.uiState.value.message shouldBe ScanMessage.PictureUnreadable
            vm.onEvent(ScanEvent.MessageShown)
            vm.uiState.value.message
                .shouldBeNull()

            pictures = PictureReader { emptyList() }
            vm.onEvent(ScanEvent.PicturePicked(Uri.EMPTY))
            runCurrent()
            vm.uiState.value.message shouldBe ScanMessage.NoCodeInPicture
        }

    @Test
    fun slowPicture_showsThatItIsBeingRead_aQuickOneDoesNot() =
        runTest(main) {
            val slow = CompletableDeferred<List<DecodedBarcode>?>()
            pictures = PictureReader { slow.await() }
            val vm = viewModel()

            vm.onEvent(ScanEvent.PicturePicked(Uri.EMPTY))
            advanceTimeBy(299)
            vm.uiState.value.readingPicture shouldBe false
            advanceTimeBy(2)
            vm.uiState.value.readingPicture shouldBe true

            slow.complete(emptyList())
            runCurrent()
            vm.uiState.value.readingPicture shouldBe false
        }

    /** Android stops the app in the background while a result is open. */
    @Test
    fun afterAndroidStoppedTheApp_theResultIsBack_andNotCountedAgain() =
        runTest(main) {
            val saved = SavedStateHandle()
            viewModel(saved).scan("hello", now = 0)

            val vm = viewModel(saved)
            runCurrent()

            vm.result.code.text shouldBe "hello"
            vm.result.outcome.saved
                .shouldNotBeNull()
                .scanCount shouldBe 1
        }

    @Test
    fun aClosedResult_doesNotComeBack() =
        runTest(main) {
            val saved = SavedStateHandle()
            viewModel(saved).run {
                scan("hello", now = 0)
                onEvent(ScanEvent.SheetClosed)
            }

            val vm = viewModel(saved)
            runCurrent()

            vm.sheet.shouldBeNull()
        }
}
