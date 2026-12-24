package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.testing.scannedText
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The forms of ui-build-plan.md §8, each picture opened and compared with the mock, and each whole code scanned. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h800dp-xhdpi")
class CodeFormScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val read = ReadCodeText({ error("a form has no link to check") }, Dispatchers.Unconfined)

    private fun form(
        kind: CodeKind,
        vararg texts: Pair<FormField, String>,
        look: QrLook = QrLook.CLASSIC,
    ): MakeCodeUiState {
        val forms = texts.fold(CodeForms()) { forms, (field, text) -> forms.with(field, text) }
        val found = runBlocking { read(forms, kind) } as? CodeText.Ready
        val made = found?.let { MadeCode.of(it.text, it.payload, null) }
        return MakeCodeUiState(
            code = if (made == null) CodeOnShow.None else CodeOnShow.Ready(made, null),
            look = look,
            kind = kind,
            forms = forms,
        )
    }

    private val name = FormField.NETWORK to "Cafe Pixel"
    private val password = FormField.PASSWORD to "lemon-tart"
    private val wifi = form(CodeKind.WIFI, name, password, look = QrLook.CANDY)
    private val contact =
        form(
            CodeKind.CONTACT,
            FormField.FIRST_NAME to "Ana",
            FormField.LAST_NAME to "Lima",
            FormField.PHONE to "+1 555 0100",
            FormField.EMAIL to "ana@example.org",
            FormField.COMPANY to "Pixel Bakery",
            FormField.WEBSITE to "example.org",
        )
    private val message =
        arrayOf(FormField.SMS_TO to "+1 555 0100", FormField.SMS_BODY to "Hello!\nI'd like to book a table for two.")

    private fun states() =
        mapOf(
            "wifi_empty" to form(CodeKind.WIFI),
            "wifi_short" to form(CodeKind.WIFI, FormField.PASSWORD to "lemon"),
            "wifi_ready" to wifi,
            "wifi_open" to form(CodeKind.WIFI, name),
            "contact_empty" to form(CodeKind.CONTACT),
            "contact_ready" to contact.copy(saved = true),
            "email_empty" to form(CodeKind.EMAIL),
            "email_ready" to
                form(CodeKind.EMAIL, FormField.MAIL_TO to "ana@example.org", FormField.SUBJECT to "Lemon tart"),
            "phone_empty" to form(CodeKind.PHONE),
            "phone_ready" to form(CodeKind.PHONE, FormField.NUMBER to "+1 555 0100"),
            "message_missing" to form(CodeKind.MESSAGE, message[1]),
            "message_ready" to form(CodeKind.MESSAGE, *message, look = QrLook.TILES),
        )

    private fun path(name: String) = "src/test/screenshots/form_$name.png"

    private fun shouldScanAs(
        name: String,
        state: MakeCodeUiState,
    ) = withClue(name) {
        scannedText(File(path(name))) shouldBe (state.code as? CodeOnShow.Ready)?.made?.text
    }

    private fun capture(
        name: String,
        state: MakeCodeUiState,
        darkTheme: Boolean = false,
        options: RoborazziComposeOptions = RoborazziComposeOptions.Builder().build(),
    ) {
        captureRoboImage(path(name), roborazziComposeOptions = options) { Screen(state, darkTheme) }
        shouldScanAs(name, state)
    }

    /** After taps. Semantics clicks: no ripple, so the picture never depends on timing. */
    private fun captureAfter(
        name: String,
        state: MakeCodeUiState,
        darkTheme: Boolean = false,
        dynamicColor: Boolean = false,
        tap: () -> Unit,
    ) {
        compose.setContent { Screen(state, darkTheme, dynamicColor) }
        tap()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(path(name))
        if (name !in CUT_OFF) shouldScanAs(name, state)
    }

    private fun openKinds() =
        compose
            .onNode(hasContentDescription("Show Kind", substring = true))
            .performSemanticsAction(SemanticsActions.OnClick)

    private fun edit() =
        compose
            .onNodeWithTag("link_input_folded")
            .performSemanticsAction(SemanticsActions.OnClick)

    private fun showPassword() =
        compose.onNodeWithContentDescription("Show Password").performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun everyForm_light() = states().forEach { (name, state) -> capture("${name}_light", state) }

    @Test
    fun everyForm_dark() = states().forEach { (name, state) -> capture("${name}_dark", state, darkTheme = true) }

    @Test
    fun kinds_light() = captureAfter("kinds_light", MakeCodeUiState()) { openKinds() }

    @Test
    fun kinds_dark() = captureAfter("kinds_dark", form(CodeKind.WIFI), darkTheme = true) { openKinds() }

    @Test
    fun wifiTyping_light() = captureAfter("wifi_typing_light", wifi) { edit() }

    @Test
    fun wifiShown_dark() =
        captureAfter("wifi_shown_dark", wifi, darkTheme = true, dynamicColor = true) {
            edit()
            showPassword()
        }

    @Test
    @Config(qualifiers = "w411dp-h1100dp-xhdpi")
    fun contactTyping_light() = captureAfter("contact_typing_light", contact) { edit() }

    @Test
    @Config(qualifiers = "w411dp-h1100dp-xhdpi")
    fun contactTyping_dark() = captureAfter("contact_typing_dark", contact, darkTheme = true) { edit() }

    @Test
    fun messageTyping_light() = captureAfter("message_typing_light", form(CodeKind.MESSAGE, *message)) { edit() }

    @Test
    @Config(qualifiers = "w840dp-h800dp-xhdpi")
    fun wifi_tablet() = captureAfter("wifi_tablet", wifi) { edit() }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun wifi_smallPhone() = captureAfter("wifi_smallPhone", wifi) { edit() }

    @Test
    @Config(qualifiers = "w800dp-h411dp-xhdpi")
    fun wifi_landscape() = captureAfter("wifi_landscape", wifi) { edit() }

    @Test
    @Config(sdk = [26])
    fun wifi_android8() = capture("wifi_android8", wifi)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun fontScale2() {
        val big = RoborazziComposeOptions.Builder().fontScale(2f).build()
        capture("wifi_fontScale2", form(CodeKind.WIFI, FormField.PASSWORD to "lemon"), options = big)
        capture("contact_fontScale2", contact, options = big)
    }

    private companion object {
        /** Here the code goes on below the edge. */
        val CUT_OFF = setOf("wifi_smallPhone", "wifi_landscape")
    }
}
