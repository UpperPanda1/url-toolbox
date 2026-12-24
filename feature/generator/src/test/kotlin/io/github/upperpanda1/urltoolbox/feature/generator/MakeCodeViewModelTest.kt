package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.MadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.NewMadeCode
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class MakeCodeViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val engine by lazy { UrlEngineFactory.create() }
    private val pending = PendingCodeInput()
    private var savedState = SavedStateHandle()
    private var store: DataStore<Preferences>? = null
    private lateinit var settings: SettingsRepository

    private val stored = mutableListOf<NewMadeCode>()
    private var phoneFull = false

    /** Holds back the storing. */
    private var saving: CompletableDeferred<Unit>? = null

    private val codes =
        object : MadeCodeRepository {
            override suspend fun save(code: NewMadeCode): SavedItem? {
                saving?.await()
                if (phoneFull) return null
                stored += code
                return SavedItem(
                    1,
                    ItemKind.GENERATED,
                    code.text,
                    code.type,
                    BarcodeFormat.QR_CODE,
                    code.verdict,
                    null,
                    ItemSource.GENERATOR,
                    1,
                    0,
                    0,
                    look = code.look,
                )
            }
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        initOkHttpForTests()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** @param working where texts are read and codes are made. */
    private fun TestScope.viewModel(working: CoroutineDispatcher = dispatcher): MakeCodeViewModel {
        val file = folder.root.resolve("s.preferences_pb")
        // One per file: a second view model in the same test is the app started again.
        val kept =
            store
                ?: PreferenceDataStoreFactory
                    .create(
                        scope = backgroundScope,
                        produceFile = { file },
                    ).also { store = it }
        settings = SettingsRepository(kept)
        val vm =
            MakeCodeViewModel(ReadCodeText({ engine }, working), codes, settings, pending, savedState, working)
        backgroundScope.launch { vm.uiState.collect { } }
        runCurrent()
        return vm
    }

    private fun TestScope.send(
        vm: MakeCodeViewModel,
        vararg events: MakeCodeEvent,
    ) {
        events.forEach(vm::onEvent)
        runCurrent()
    }

    private fun TestScope.type(
        vm: MakeCodeViewModel,
        text: String,
    ) = send(vm, MakeCodeEvent.InputChanged(text))

    private val MakeCodeViewModel.state get() = uiState.value
    private val MakeCodeViewModel.ready get() = state.code.shouldBeInstanceOf<CodeOnShow.Ready>()
    private val MakeCodeViewModel.text get() = ready.made.text

    @Test
    fun atFirst_isEmptyAndClassic() = runTest(dispatcher) { viewModel().state shouldBe MakeCodeUiState() }

    @Test
    fun typing_makesTheCode_andKeepsNothing() =
        runTest(dispatcher) {
            val vm = viewModel()

            type(vm, "Table 12")

            vm.text shouldBe "Table 12"
            vm.ready.inspection.shouldBeNull()
            vm.state.saved shouldBe false
            stored.shouldBeEmpty()

            type(vm, "  ")
            vm.state.code shouldBe CodeOnShow.None
        }

    @Test
    fun aLink_isCleaned_andPutBackChangesTheCode() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "https://shop.example.com/sale?utm_source=mail&fbclid=1")
            vm.text shouldBe "https://shop.example.com/sale"
            vm.ready.made.registrableDomain shouldBe "example.com"

            send(vm, MakeCodeEvent.PutBack("utm_source"))

            vm.text shouldBe "https://shop.example.com/sale?utm_source=mail"

            // Other text, other parts: what was put back belonged to the link before.
            type(vm, "https://example.org/?utm_source=mail")
            vm.text shouldBe "https://example.org/"
        }

    /** Holds every piece of work back until the test runs it, in any order. */
    private class HeldBack : CoroutineDispatcher() {
        val waiting = ArrayDeque<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            waiting += block
        }
    }

    /** Review focus 3: the code on screen belongs to the text on screen. */
    @Test
    fun aSlowFirstText_neverOvertakesALaterOne() =
        runTest(dispatcher) {
            val slow = HeldBack()
            val vm = viewModel(working = slow)

            type(vm, "first")
            type(vm, "second")
            // The newest work first, the oldest last, until nothing is left.
            while (slow.waiting.isNotEmpty()) {
                slow.waiting.removeLast().run()
                runCurrent()
            }

            vm.text shouldBe "second"
        }

    @Test
    fun tooLong_andDense() =
        runTest(dispatcher) {
            val vm = viewModel()

            type(vm, "a".repeat(2_331))
            vm.ready.dense shouldBe true
            type(vm, "a".repeat(2_332))
            vm.state.code shouldBe CodeOnShow.TooLong
            type(vm, "a".repeat(600))
            vm.ready.dense shouldBe false
        }

    @Test
    fun save_keepsWhatIsOnScreen() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "http://shop.example.com:8080/cart?utm_source=mail")
            send(vm, MakeCodeEvent.LookChosen(QrLook.TILES))

            send(vm, MakeCodeEvent.Save)

            stored shouldContainExactly
                listOf(
                    NewMadeCode(
                        "http://shop.example.com:8080/cart",
                        ContentType.URL,
                        Verdict.CAUTION,
                        QrLook.TILES,
                    ),
                )
            vm.state.saved shouldBe true
        }

    /** The look goes by way of the settings file; a quick tap on Save must not get ahead of it. */
    @Test
    fun saveRightAfterALookWasChosen_keepsThatLook() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")

            send(vm, MakeCodeEvent.LookChosen(QrLook.CANDY), MakeCodeEvent.Save)

            stored.single().look shouldBe QrLook.CANDY
            vm.state.saved shouldBe true
        }

    @Test
    fun aDoubleTap_savesOnce() =
        runTest(dispatcher) {
            saving = CompletableDeferred()
            val vm = viewModel()
            type(vm, "Table 12")

            send(vm, MakeCodeEvent.Save, MakeCodeEvent.Save)
            saving!!.complete(Unit)
            runCurrent()

            stored.size shouldBe 1
        }

    @Test
    fun changedAfterSaving_isNotSaved() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")
            send(vm, MakeCodeEvent.Save)

            type(vm, "Table 13")

            vm.state.saved shouldBe false
        }

    /** The repository updates the item with the same text, so this is the same one in another look. */
    @Test
    fun anotherLookAfterSaving_canBeSavedToo() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")
            send(vm, MakeCodeEvent.Save)

            send(vm, MakeCodeEvent.LookChosen(QrLook.CANDY))
            vm.state.saved shouldBe false
            send(vm, MakeCodeEvent.Save)

            vm.state.saved shouldBe true
            stored.map { it.text to it.look } shouldContainExactly
                listOf("Table 12" to QrLook.CLASSIC, "Table 12" to QrLook.CANDY)
        }

    /** The reader typed on while it was being stored: the new text isn't in the Library. */
    @Test
    fun changedWhileSaving_isNotSaved() =
        runTest(dispatcher) {
            saving = CompletableDeferred()
            val vm = viewModel()
            type(vm, "Table 12")
            send(vm, MakeCodeEvent.Save)

            type(vm, "Table 13")
            saving!!.complete(Unit)
            runCurrent()

            vm.state.saved shouldBe false
            stored.single().text shouldBe "Table 12"
        }

    @Test
    fun aFullPhone_isSaidOnce() =
        runTest(dispatcher) {
            phoneFull = true
            val vm = viewModel()
            type(vm, "Table 12")

            send(vm, MakeCodeEvent.Save)
            vm.state.saveFailed shouldBe true
            vm.state.saved shouldBe false
            send(vm, MakeCodeEvent.SaveFailureShown)
            vm.state.saveFailed shouldBe false

            phoneFull = false
            send(vm, MakeCodeEvent.Save)
            vm.state.saved shouldBe true
        }

    @Test
    fun theLook_isRemembered() =
        runTest(dispatcher) {
            val vm = viewModel()

            send(vm, MakeCodeEvent.LookChosen(QrLook.CANDY))

            vm.state.look shouldBe QrLook.CANDY
            settings.look.first() shouldBe QrLook.CANDY
        }

    /** From a result: used exactly as it stands there, in place of what was here, and only once. */
    @Test
    fun aHandedOverText_replacesWhatWasThere_andIsNotCleaned() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")
            send(vm, MakeCodeEvent.Save)

            pending.offer("https://shop.example.com/sale?utm_source=mail")
            runCurrent()

            vm.text shouldBe "https://shop.example.com/sale?utm_source=mail"
            vm.state.saved shouldBe false
            pending.text.value.shouldBeNull()

            // Typed on, it is a text like any other again.
            type(vm, "https://shop.example.com/sales?utm_source=mail")
            vm.text shouldBe "https://shop.example.com/sales"
        }

    /** The text of a code can hold a password: until there is a name to fold it to, the field stays empty. */
    @Test
    fun aHandedOverText_isNotShownRaw_whileItsCodeIsWorkedOut() =
        runTest(dispatcher) {
            val slow = HeldBack()
            val vm = viewModel(working = slow)

            pending.offer("WIFI:S:Cafe;T:WPA;P:lemon-tart-42;;")
            runCurrent()

            vm.state.input shouldBe ""
            while (slow.waiting.isNotEmpty()) {
                slow.waiting.removeFirst().run()
                runCurrent()
            }
            vm.text shouldBe "WIFI:S:Cafe;T:WPA;P:lemon-tart-42;;"
            vm.state.input shouldBe "WIFI:S:Cafe;T:WPA;P:lemon-tart-42;;"
        }

    @Test
    fun another_startsAnew() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")
            send(vm, MakeCodeEvent.Save)

            send(vm, MakeCodeEvent.Another)

            vm.state shouldBe MakeCodeUiState()
        }

    /** Android ended the app in the background: the same code, as it was, and still known to be saved. */
    @Test
    fun afterARestart_everythingIsAsItWas() =
        runTest(dispatcher) {
            val vm = viewModel()
            val card = " BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Ada\r\nEND:VCARD\r\n"
            pending.offer(card)
            runCurrent()
            send(vm, MakeCodeEvent.LookChosen(QrLook.TILES))
            send(vm, MakeCodeEvent.Save)

            restart()
            val again = viewModel()
            again.text shouldBe card
            again.state.look shouldBe QrLook.TILES
            again.state.saved shouldBe true

            type(again, "https://shop.example.com/sale?utm_source=mail")
            send(again, MakeCodeEvent.PutBack("utm_source"))
            restart()
            viewModel().let {
                it.text shouldBe "https://shop.example.com/sale?utm_source=mail"
                it.state.saved shouldBe false
            }
        }

    /** Saved state has little room. A part of a text would make a code that says something else. */
    @Test
    fun afterARestart_aHugeTextIsGone_notCut() =
        runTest(dispatcher) {
            type(viewModel(), "a".repeat(10_001))

            restart()

            viewModel().state shouldBe MakeCodeUiState()
        }

    private fun TestScope.fill(
        vm: MakeCodeViewModel,
        vararg texts: Pair<FormField, String>,
    ) = send(vm, *texts.map { (field, text) -> MakeCodeEvent.FieldChanged(field, text) }.toTypedArray())

    private fun TestScope.wifi(vm: MakeCodeViewModel) {
        send(vm, MakeCodeEvent.KindChosen(CodeKind.WIFI))
        fill(vm, FormField.NETWORK to "Cafe Pixel", FormField.PASSWORD to "lemon-tart")
    }

    @Test
    fun aForm_makesTheCodeAsSoonAsItHasEnough() =
        runTest(dispatcher) {
            val vm = viewModel()
            send(vm, MakeCodeEvent.KindChosen(CodeKind.WIFI))
            vm.state.code shouldBe CodeOnShow.None

            fill(vm, FormField.PASSWORD to "lemon-tart")
            vm.state.code shouldBe CodeOnShow.None
            fill(vm, FormField.NETWORK to "Cafe Pixel")

            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;"
            vm.ready.made.payload shouldBe Payload.Wifi("Cafe Pixel", "lemon-tart", WifiSecurity.WPA, false)

            send(vm, MakeCodeEvent.HiddenNetworkChanged(true))
            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;H:true;;"
            fill(vm, FormField.NETWORK to "")
            vm.state.code shouldBe CodeOnShow.None
        }

    @Test
    fun aForm_isSavedAsItsKind_andNotAnyMoreWhenItChanges() =
        runTest(dispatcher) {
            val vm = viewModel()
            wifi(vm)

            send(vm, MakeCodeEvent.Save)

            stored.single() shouldBe
                NewMadeCode("WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;", ContentType.WIFI, null, QrLook.CLASSIC)
            vm.state.saved shouldBe true
            fill(vm, FormField.PASSWORD to "lemon-tarts")
            vm.state.saved shouldBe false
        }

    @Test
    fun aFormThatIsTooLong_saysSo() =
        runTest(dispatcher) {
            val vm = viewModel()
            send(vm, MakeCodeEvent.KindChosen(CodeKind.MESSAGE))

            fill(vm, FormField.SMS_TO to "+15550100", FormField.SMS_BODY to "a".repeat(2_400))

            vm.state.code shouldBe CodeOnShow.TooLong
        }

    @Test
    fun everyKind_keepsWhatWasTypedThere() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")
            wifi(vm)
            send(vm, MakeCodeEvent.KindChosen(CodeKind.PHONE))
            fill(vm, FormField.NUMBER to "+1 555 0100")
            vm.text shouldBe "tel:+15550100"

            send(vm, MakeCodeEvent.KindChosen(CodeKind.TEXT))
            vm.text shouldBe "Table 12"
            send(vm, MakeCodeEvent.KindChosen(CodeKind.WIFI))
            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;"
        }

    /** Review focus of M4b: never the other kind's code, not even while the next one is worked out. */
    @Test
    fun anotherKind_neverShowsTheCodeOfTheLastOne() =
        runTest(dispatcher) {
            val slow = HeldBack()
            val vm = viewModel(working = slow)
            wifi(vm)
            finish(slow)
            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;"
            type(vm, "Table 12")
            finish(slow)

            send(vm, MakeCodeEvent.KindChosen(CodeKind.WIFI))

            vm.state.kind shouldBe CodeKind.WIFI
            vm.state.code shouldBe CodeOnShow.None
            finish(slow)
            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;"
        }

    private fun TestScope.finish(slow: HeldBack) {
        while (slow.waiting.isNotEmpty()) {
            slow.waiting.removeFirst().run()
            runCurrent()
        }
    }

    /** The code must not blink at each letter, also when a text came from a result before. */
    @Test
    fun typingInAForm_keepsTheLastCodeOnShow_untilTheNextIsThere() =
        runTest(dispatcher) {
            val slow = HeldBack()
            val vm = viewModel(working = slow)
            pending.offer("Table 12")
            runCurrent()
            wifi(vm)
            finish(slow)

            fill(vm, FormField.PASSWORD to "lemon-tarts")

            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;"
            finish(slow)
            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tarts;;"
        }

    @Test
    fun aHandedOverText_goesToLinkOrText_andLeavesTheForms() =
        runTest(dispatcher) {
            val vm = viewModel()
            wifi(vm)

            pending.offer("WIFI:S:Bar;T:WPA2-EAP;I:ann;P:secret;;")
            runCurrent()

            vm.state.kind shouldBe CodeKind.TEXT
            vm.text shouldBe "WIFI:S:Bar;T:WPA2-EAP;I:ann;P:secret;;"
            send(vm, MakeCodeEvent.KindChosen(CodeKind.WIFI))
            vm.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;;"
            send(vm, MakeCodeEvent.KindChosen(CodeKind.TEXT))
            // Still used to the last character, not read as something typed.
            vm.text shouldBe "WIFI:S:Bar;T:WPA2-EAP;I:ann;P:secret;;"
        }

    @Test
    fun another_emptiesOnlyThisForm() =
        runTest(dispatcher) {
            val vm = viewModel()
            type(vm, "Table 12")
            wifi(vm)

            send(vm, MakeCodeEvent.Another)

            vm.state shouldBe MakeCodeUiState(input = "Table 12", kind = CodeKind.WIFI)
            send(vm, MakeCodeEvent.KindChosen(CodeKind.TEXT))
            vm.text shouldBe "Table 12"
        }

    @Test
    fun afterARestart_kindAndFormsAreBack() =
        runTest(dispatcher) {
            val vm = viewModel()
            wifi(vm)
            send(vm, MakeCodeEvent.HiddenNetworkChanged(true))
            send(vm, MakeCodeEvent.Save)

            restart()

            val again = viewModel()
            again.state.kind shouldBe CodeKind.WIFI
            again.text shouldBe "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart;H:true;;"
            again.state.saved shouldBe true
        }

    @Test
    fun afterARestart_aHugeFieldIsGone_notCut() =
        runTest(dispatcher) {
            val vm = viewModel()
            send(vm, MakeCodeEvent.KindChosen(CodeKind.MESSAGE))
            fill(vm, FormField.SMS_TO to "+15550100", FormField.SMS_BODY to "a".repeat(5_001))

            restart()

            viewModel().text shouldBe "sms:+15550100"
        }

    private fun restart() {
        savedState = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) })
    }
}
