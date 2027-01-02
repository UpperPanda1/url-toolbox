package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.Hop
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop
import io.github.upperpanda1.urltoolbox.core.url.trace.assess
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An old copy is offered where a page is gone, and nowhere else (ui-build-plan.md §18). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class OldCopyScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine by lazy { UrlEngineFactory.create() }
    private val opened = mutableListOf<String>()
    private var state by mutableStateOf(CheckUiState())

    @Before
    fun setUp() {
        initOkHttpForTests()
        compose.setContent {
            UrlToolboxTheme(dynamicColor = false) {
                CheckScreen(state, {}, {}, { opened.add(it) }, {}, {}, {}, {})
            }
        }
    }

    private fun traced(
        stop: TraceStop,
        status: Int?,
    ) {
        val page = Hop("https://www.example.org/a?b=c#d", status)
        val hops = listOf(Hop("https://bit.ly/3xYz", 301, LeftBy.REDIRECT), page)
        state =
            CheckUiState(
                "https://bit.ly/3xYz",
                CheckResult.Checked(engine.inspectAll("https://bit.ly/3xYz")),
                TraceState.Done(TraceResult(hops, stop).assess(engine), viaProxy = false),
            )
        compose.waitForIdle()
    }

    @Test
    fun aPageThatIsGone_offersItsOldCopies_ofThePageAndNotOfTheShortLink() {
        for ((stop, status) in listOf(
            TraceStop.ServerAnswered(404) to 404,
            TraceStop.ServerAnswered(410) to 410,
            TraceStop.Failed(FailReason.NAME_NOT_FOUND) to null,
        )) {
            opened.clear()
            traced(stop, status)
            compose.onNodeWithText("web.archive.org may have kept this page. It learns the link.").assertExists()
            compose.onNodeWithText("Look for an old copy").performScrollTo().performClick()
            opened shouldContainExactly listOf("https://web.archive.org/web/*/https://www.example.org/a?b=c")
        }
    }

    @Test
    fun aPageThatIsStillThere_orMayBe_doesnt() {
        for ((stop, status) in listOf(
            TraceStop.Destination to 200,
            TraceStop.ServerAnswered(403) to 403,
            TraceStop.ServerAnswered(503) to 503,
            TraceStop.Failed(FailReason.TIMEOUT) to null,
            TraceStop.Failed(FailReason.OFFLINE) to null,
            TraceStop.TlsProblem to null,
        )) {
            traced(stop, status)
            compose.onNodeWithText("Look for an old copy").assertDoesNotExist()
        }
    }
}
