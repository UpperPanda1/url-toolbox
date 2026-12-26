package io.github.upperpanda1.urltoolbox.feature.settings

import android.os.Bundle
import android.os.Parcel
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SecretBox
import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner.TINYURL
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner.T_LY
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

/** The page with its real view model and a real file; only Android's key store is made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class KeysScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    /** Turns the letters round. As with the real one, the same key never looks the same twice. */
    private val box =
        object : SecretBox {
            var full = false
            var lost = false
            private var times: Byte = 0

            override suspend fun seal(
                plain: ByteArray,
                owner: String,
            ) = if (full) throw IOException("full") else plain.reversedArray() + ++times

            override suspend fun open(
                sealed: ByteArray,
                owner: String,
            ) = if (lost) null else sealed.dropLast(1).toByteArray().reversedArray()
        }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keys by lazy { ApiKeyStore.of(box, scope) { folder.root.resolve("k.preferences_pb") } }
    private val opened = mutableListOf<String>()
    private var hasBrowser = true

    @After
    fun tearDown() = scope.cancel()

    private fun show() {
        val vm = KeysViewModel(keys)
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                val state by vm.uiState.collectAsState()
                KeysScreen(state, vm::onEvent, onBack = {}, onOpenLink = {
                    opened += it
                    hasBrowser
                })
            }
        }
        waitFor("t.ly")
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText(text).assertExists() }.isSuccess }

    private fun gone(text: String) =
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText(text).assertDoesNotExist() }.isSuccess }

    private fun tap(spoken: String) = compose.onNodeWithContentDescription(spoken).performScrollTo().performClick()

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun type(text: String) = compose.onNodeWithTag("key_field").performTextReplacement(text)

    private fun stored(owner: KeyOwner) = runBlocking { keys.read(owner) }

    private val key = ApiKey.of("made-up-key-1")!!

    @Test
    fun virusTotal_saysWhatItIsFor_andWhereItsKeyIs() {
        show()
        waitFor("Free, for private use only. With one, Check can ask VirusTotal about a link.")
        tap("Get a key from virustotal.com")
        opened shouldBe listOf("https://www.virustotal.com/gui/my-apikey")

        tap("Add key for virustotal.com")
        waitFor("On virustotal.com it is in the menu under your name, API key.")
        type("made-up-key-1")
        inDialog("Save").performClick()
        gone("Key for virustotal.com")

        stored(KeyOwner.VIRUSTOTAL) shouldBe StoredKey.Readable(key)
        stored(T_LY) shouldBe StoredKey.None
    }

    @Test
    fun add_replace_remove() {
        show()
        tap("Add key for t.ly")
        waitFor("On t.ly it is under Settings, API.")
        type("  Bearer made-up-key-1\n")
        inDialog("Save").performClick()

        waitFor("Key saved.")
        gone("Key for t.ly")
        stored(T_LY) shouldBe StoredKey.Readable(key)
        stored(TINYURL) shouldBe StoredKey.None

        tap("Replace key for t.ly")
        // What was saved isn't shown again, not even as dots.
        compose
            .onNodeWithTag("key_field")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text shouldBe ""
        type("made-up-key-2")
        compose.onNodeWithTag("key_field").performImeAction()
        gone("Key for t.ly")
        stored(T_LY) shouldBe StoredKey.Readable(ApiKey.of("made-up-key-2")!!)

        tap("Remove key for t.ly")
        waitFor("It still works on t.ly until you delete it there.")
        inDialog("Cancel").performClick()
        stored(T_LY) shouldBe StoredKey.Readable(ApiKey.of("made-up-key-2")!!)
        tap("Remove key for t.ly")
        inDialog("Remove").performClick()
        gone("Key saved.")
        stored(T_LY) shouldBe StoredKey.None
    }

    /** Nothing is sent to try it out, so what can't be a key is said here. */
    @Test
    fun whatCanNotBeAKey_hasNoSave() {
        show()
        tap("Add key for tinyurl.com")
        inDialog("Save").assertDoesNotExist()
        // Someone may just be typing.
        type("short")
        inDialog("Save").assertDoesNotExist()
        compose.onNodeWithText("That doesn't look like a key.").assertDoesNotExist()
        for (wrong in listOf("made up key", "made-\u00FCp-key", "k".repeat(5_000))) {
            type(wrong)
            waitFor("That doesn't look like a key.")
            inDialog("Save").assertDoesNotExist()
            compose.onNodeWithTag("key_field").performImeAction()
        }
        type("made-up-key-1")
        inDialog("Save").assertExists()
        inDialog("Cancel").performClick()
        stored(TINYURL) shouldBe StoredKey.None
    }

    @Test
    fun aFullPhone_keepsTheDialogWithTheKeyInIt() {
        box.full = true
        show()
        tap("Add key for t.ly")
        type("made-up-key-1")
        inDialog("Save").performClick()
        waitFor("Couldn't save the key. Try again.")

        box.full = false
        inDialog("Save").performClick()
        waitFor("Key saved.")
        stored(T_LY) shouldBe StoredKey.Readable(key)
    }

    @Test
    fun aKeyThatCanNotBeOpened_isSaid_andCanBeAddedAgain() {
        runBlocking { keys.save(T_LY, key) }
        box.lost = true
        show()
        waitFor("This key can't be read any more")
        compose.onNodeWithText("Key saved.").assertDoesNotExist()

        box.lost = false
        tap("Add key for t.ly")
        type("made-up-key-1")
        inDialog("Save").performClick()
        waitFor("Key saved.")
        gone("This key can't be read any more")
    }

    @Test
    fun getAKey_opensTheServicesPage_orOffersToCopyIt() {
        show()
        tap("Get a key from tinyurl.com")
        opened shouldContainExactly listOf("https://tinyurl.com/app/settings/api")

        hasBrowser = false
        tap("Get a key from spoo.me")
        waitFor("Copy")
    }

    /** Turning the phone writes everything a screen saves into a parcel, which Android may keep on disk. */
    @Test
    fun aTypedKey_isNotInTheSavedState() {
        show()
        tap("Add key for t.ly")
        type("made-up-key-1")
        compose.onNodeWithContentDescription("Show Key").performClick()
        compose.waitForIdle()

        val state = Bundle()
        compose.runOnUiThread {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(
                compose.activity,
                state,
            )
        }
        val parcel = Parcel.obtain()
        parcel.writeBundle(state)
        val saved = parcel.marshall()
        parcel.recycle()

        (saved.size > 100) shouldBe true
        for (letters in listOf(Charsets.UTF_8, Charsets.UTF_16LE)) saved.toString(letters) shouldNotContain "made-up"
    }
}
