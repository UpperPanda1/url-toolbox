package io.github.upperpanda1.urltoolbox.store

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.CodeReading
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.data.ScanOutcome
import io.github.upperpanda1.urltoolbox.core.data.ScannedCode
import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.screenshots.recordWindows
import io.github.upperpanda1.urltoolbox.core.ui.WordTabs
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import io.github.upperpanda1.urltoolbox.feature.check.CheckResult
import io.github.upperpanda1.urltoolbox.feature.check.CheckScreen
import io.github.upperpanda1.urltoolbox.feature.check.CheckUiState
import io.github.upperpanda1.urltoolbox.feature.check.KeptState
import io.github.upperpanda1.urltoolbox.feature.check.TraceState
import io.github.upperpanda1.urltoolbox.feature.generator.CodeOnShow
import io.github.upperpanda1.urltoolbox.feature.generator.CodeText
import io.github.upperpanda1.urltoolbox.feature.generator.MakeCodeScreen
import io.github.upperpanda1.urltoolbox.feature.generator.MakeCodeUiState
import io.github.upperpanda1.urltoolbox.feature.generator.ReadCodeText
import io.github.upperpanda1.urltoolbox.feature.library.LibraryScreen
import io.github.upperpanda1.urltoolbox.feature.library.LibraryUiState
import io.github.upperpanda1.urltoolbox.feature.library.historyDays
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanActions
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanScreen
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanSheet
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanUiState
import io.github.upperpanda1.urltoolbox.feature.scanner.ScanView
import io.github.upperpanda1.urltoolbox.feature.shortener.ShortenScreen
import io.github.upperpanda1.urltoolbox.feature.shortener.ShortenStep
import io.github.upperpanda1.urltoolbox.feature.shortener.ShortenUiState
import io.github.upperpanda1.urltoolbox.feature.shortener.firstLinkIn
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf
import io.github.upperpanda1.urltoolbox.ui.ShellScreens
import io.github.upperpanda1.urltoolbox.ui.UrlToolboxShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

/**
 * The pictures on the app's page in F-Droid: the app's own screens in its own frame, filled by its own engine. The gate
 * compares them like every other picture, so they can't show an app of the past. Numbers are their order there.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w400dp-h800dp-xxhdpi")
class StorePicturesTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }
    private val navigation = ResultNavigation({ true }, {}, {}, {})

    @Before
    fun setUp() {
        OkHttp.initialize(ApplicationProvider.getApplicationContext())
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun picture(
        number: Int,
        tab: String,
        screens: ShellScreens,
        dark: Boolean = false,
    ) {
        compose.setContent {
            UrlToolboxTheme(darkTheme = dark, dynamicColor = false) { UrlToolboxShell(screens = screens) }
        }
        // Without a finger, so that no ripple is in the picture.
        compose.onNodeWithTag("nav_$tab").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        recordWindows("../fastlane/metadata/android/en-US/images/phoneScreenshots/$number.png")
    }

    private fun check(state: CheckUiState) =
        ShellScreens(check = { CheckScreen(state, {}, {}, { true }, {}, {}, {}, {}) }, scan = {})

    private fun checked(
        text: String,
        actionLink: String = text,
    ) = CheckUiState(text, CheckResult.Checked(engine.inspectAll(text)), kept = KeptState(actionLink))

    @Test
    fun one_aLookalikeIsCaught() = picture(1, "Check", check(checked("https://paypa1.com/signin")))

    @Test
    fun two_whereAShortLinkGoes() {
        val hops =
            listOf(
                Hop("https://bit.ly/3xYz", 301, LeftBy.REDIRECT),
                Hop("https://www.example.org/spring-recipes", 200),
            )
        val trace = TraceResult(hops, TraceStop.Destination).assess(engine)
        val state =
            checked(
                "https://bit.ly/3xYz",
                hops.last().url,
            ).copy(trace = TraceState.Done(trace, viaProxy = false))
        picture(2, "Check", check(state))
    }

    @Test
    fun three_aScannedLink() {
        val text = "http://shop.example.com/menu?utm_source=poster"
        val code = ScannedCode(text, BarcodeFormat.QR_CODE, ItemSource.CAMERA)
        val outcome = ScanOutcome(CodeReading(PayloadParser.parse(text), engine.inspectUrl(text)), item(text))
        val state = ScanUiState(sheet = ScanSheet.Result(code, outcome))
        val screens =
            ShellScreens(
                scan = { ScanScreen(state, ScanView.Camera, ScanActions({}, {}, {}, {}, {}), navigation, {}) {} },
            )
        picture(3, "Scan", screens)
    }

    @Composable
    private fun Words(half: MakeHalf) = WordTabs(MakeHalf.entries.map { stringResource(it.label) }, half.ordinal) {}

    @Test
    fun four_aCodeOfOnesOwn() {
        val read = ReadCodeText({ engine }, Dispatchers.Unconfined)
        val found = runBlocking { read(LEMON, false, emptySet()) } as CodeText.Ready
        val made = checkNotNull(MadeCode.of(found.text, found.payload, found.inspection))
        val state = MakeCodeUiState(LEMON, CodeOnShow.Ready(made, found.inspection), QrLook.CANDY, saved = true)
        val screens =
            ShellScreens(scan = {}, make = { half, _ -> MakeCodeScreen(state, {}, {}, header = { Words(half) }) })
        picture(4, "Make", screens)
    }

    @Test
    fun five_theLibrary() {
        val now = Instant.parse("2026-12-23T15:00:00Z")
        val items = library(now)
        val state =
            LibraryUiState(
                ready = true,
                days = historyDays(items, now, ZoneOffset.UTC),
                kinds = items.map { it.kind }.toSet(),
            )
        picture(5, "Library", ShellScreens(scan = {}, library = { LibraryScreen(state, {}, {}, {}, navigation) }))
    }

    @Test
    fun six_aShortLink_inTheDark() {
        val link = NewShortLink(ShortenerId.SPOO_ME, "https://spoo.me/x7Kq2a", LEMON, null, null)
        val state =
            ShortenUiState(
                LEMON,
                firstLinkIn(LEMON, engine.inspectAll(LEMON)),
                step = ShortenStep.Done(ShortenResult.Made(link, item(link.shortUrl, ItemKind.SHORT_LINK), false)),
            )
        val screens =
            ShellScreens(
                scan = {},
                make = { _, _ -> ShortenScreen(state, {}, {}, {}, navigation, { Words(MakeHalf.SHORT_LINK) }) },
            )
        picture(6, "Make", screens, dark = true)
    }

    private fun library(now: Instant): List<SavedItem> =
        listOf(
            item(
                "WIFI:S:Cafe Pixel;T:WPA;P:made-up;;",
                type = ContentType.WIFI,
            ).labelled("Cafe Wi-Fi", LabelColor.PINK),
            item(LEMON, ItemKind.GENERATED).labelled("Lemon tart", LabelColor.BLUE),
            item("https://spoo.me/x7Kq2a", ItemKind.SHORT_LINK).copy(service = ShortenerId.SPOO_ME, longUrl = LEMON),
            item("MECARD:N:Lovelace,Ada;TEL:123;;", type = ContentType.CONTACT),
            item("4006381333931", type = ContentType.PRODUCT).labelled("Good pencils", LabelColor.TEAL),
            item("Table 12, order at the bar", type = ContentType.TEXT),
        ).mapIndexed { index, item ->
            val at = now.minusSeconds(AGES[index]).toEpochMilli()
            item.copy(id = index + 1L, createdAt = at, updatedAt = at)
        }

    private fun SavedItem.labelled(
        name: String,
        color: LabelColor,
    ) = copy(title = name, labelColor = color)

    private fun item(
        content: String,
        kind: ItemKind = ItemKind.SCAN,
        type: ContentType = ContentType.URL,
    ) = SavedItem(
        id = 1,
        kind = kind,
        content = content,
        contentType = type,
        format = BarcodeFormat.QR_CODE.takeIf { kind == ItemKind.SCAN },
        verdict = null,
        cleanedUrl = null,
        source = ItemSource.CAMERA,
        scanCount = 1,
        createdAt = 0,
        updatedAt = 0,
    )

    private companion object {
        const val LEMON = "https://www.example.org/spring-recipes/lemon"

        /** In seconds: four of today, two of yesterday. */
        val AGES = listOf(1_800L, 4_000L, 9_000L, 20_000L, 80_000L, 90_000L)
    }
}
