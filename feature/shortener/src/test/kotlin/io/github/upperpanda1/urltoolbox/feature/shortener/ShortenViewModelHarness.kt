package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import io.github.upperpanda1.urltoolbox.core.data.NewShortLink
import io.github.upperpanda1.urltoolbox.core.data.ShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.ShortenLink
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** The view model on a made-up clock, with made-up services and a made-up library. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ShortenViewModelHarness {
    @get:Rule
    val folder = TemporaryFolder()

    protected val dispatcher = StandardTestDispatcher()
    protected val engine by lazy { UrlEngineFactory.create() }
    protected val pending = PendingShortenInput()
    protected val savedState = SavedStateHandle()
    protected lateinit var settings: SettingsRepository

    /** What each service was asked, and what it says; [gate] holds the answer back. */
    protected val sent = mutableListOf<Triple<ShortenerId, String, String?>>()
    protected val sentKeys = mutableListOf<ApiKey?>()
    internal val box = MadeUpBox()
    protected lateinit var keys: ApiKeyStore
    protected var answer: ShortenOutcome = ShortenOutcome.Made("https://spoo.me/x7Kq2a")
    protected var gate: CompletableDeferred<Unit>? = null
    protected var storageFull = false

    /** Holds back the storing of a link that was made. */
    protected var saving: CompletableDeferred<Unit>? = null
    protected val stored = mutableListOf<NewShortLink>()

    protected val links =
        object : ShortLinkRepository {
            override suspend fun save(link: NewShortLink): SavedItem {
                saving?.await()
                if (storageFull) throw android.database.sqlite.SQLiteFullException()
                stored += link
                return item(link)
            }

            override suspend fun find(
                service: ShortenerId,
                longUrl: String,
            ) = stored.lastOrNull { it.service == service && it.longUrl == longUrl && it.ending == null }?.let(::item)
        }

    protected fun item(link: NewShortLink) =
        SavedItem(
            1,
            ItemKind.SHORT_LINK,
            link.shortUrl,
            ContentType.URL,
            null,
            link.verdict,
            null,
            ItemSource.SHORTENER,
            1,
            0,
            0,
            link.service,
            link.longUrl,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        initOkHttpForTests()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The phone's clock, in step with the test's. */
    protected fun TestScope.clock() =
        object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?) = this

            override fun instant(): Instant = NOW.plusMillis(testScheduler.currentTime)
        }

    protected suspend fun TestScope.viewModel(
        noteSeen: Boolean = true,
        beforeStart: suspend () -> Unit = {},
    ): ShortenViewModel {
        val file = folder.root.resolve("s.preferences_pb")
        settings =
            SettingsRepository(PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file }))
        if (noteSeen) settings.markShortenNoteSeen()
        keys = ApiKeyStore.of(box, backgroundScope) { folder.root.resolve("k.preferences_pb") }
        beforeStart()
        val shortener =
            ShortenLink({ service, link, ending, key ->
                sent += Triple(service, link, ending)
                sentKeys += key
                gate?.await()
                answer
            }, links, keys::read)
        val vm = ShortenViewModel(ReadLink({ engine }, dispatcher), shortener, services(), pending, savedState)
        backgroundScope.launch { vm.uiState.collect { } }
        settle()
        return vm
    }

    protected fun TestScope.services() = ServiceChoice(settings, keys, clock())

    /** Past the pause after typing, without running into what waits for a clock. */
    protected fun TestScope.settle() {
        advanceTimeBy(DEBOUNCE_MS + 50)
        runCurrent()
    }

    protected fun TestScope.type(
        vm: ShortenViewModel,
        text: String = LEMON,
    ) {
        vm.onEvent(ShortenEvent.InputChanged(text))
        settle()
    }

    protected fun TestScope.tap(
        vm: ShortenViewModel,
        service: ShortenerId = vm.uiState.value.service,
    ) {
        vm.onEvent(ShortenEvent.Shorten(service))
        settle()
    }

    protected val ShortenViewModel.state get() = uiState.value
    protected val ShortenViewModel.problem get() =
        ((state.step as ShortenStep.Form).problem as Problem.Answer?)
            ?.outcome
    protected val ShortenViewModel.made get() = (state.step as ShortenStep.Done).made

    /** The app after Android stopped it: a new ViewModel with what was saved. */
    protected fun TestScope.restarted(): ShortenViewModel {
        val again =
            ShortenViewModel(
                ReadLink({ engine }, dispatcher),
                ShortenLink({ _, _, _, _ -> answer }, links) { StoredKey.None },
                services(),
                PendingShortenInput(),
                savedState,
            )
        backgroundScope.launch { again.uiState.collect { } }
        settle()
        return again
    }

    protected companion object {
        const val LEMON = "https://www.example.org/lemon"
        val NOW: Instant = Instant.parse("2026-12-23T14:00:00Z")
    }
}
