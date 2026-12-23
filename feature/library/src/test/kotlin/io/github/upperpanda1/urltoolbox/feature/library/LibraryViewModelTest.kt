package io.github.upperpanda1.urltoolbox.feature.library

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-23T09:00:00Z")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(library: FakeLibrary) =
        LibraryViewModel(
            library,
            ReadCode({ error("no link in these tests") }, dispatcher),
            Clock.fixed(now, ZoneOffset.UTC),
            dispatcher,
        )

    private suspend fun ReceiveTurbine<LibraryUiState>.awaitUntil(
        matches: (LibraryUiState) -> Boolean,
    ): LibraryUiState {
        var state = awaitItem()
        while (!matches(state)) state = awaitItem()
        return state
    }

    private val LibraryUiState.contents get() = days.orEmpty().flatMap { day -> day.rows.map { it.item.content } }

    @Test
    fun anEmptyLibrary_isOnlyClaimedOnceItWasLookedAt() =
        runTest(dispatcher) {
            viewModel(FakeLibrary(emptyList())).uiState.test {
                awaitItem().days shouldBe null
                awaitItem().days shouldBe emptyList()
            }
        }

    @Test
    fun delete_canBeUndone_andUndoneOnlyOnce() =
        runTest(dispatcher) {
            val library = FakeLibrary(listOf(item("a", at = now), item("b", at = now.minusSeconds(9))))
            val vm = viewModel(library)
            vm.uiState.test {
                awaitUntil { it.contents == listOf("a", "b") }

                vm.onEvent(LibraryEvent.Delete(item("a").id))
                val deleted = awaitUntil { it.deleted != null && it.contents == listOf("b") }
                deleted.deleted shouldBe item("a").id

                vm.onEvent(LibraryEvent.UndoDelete)
                vm.onEvent(LibraryEvent.UndoDelete)
                awaitUntil { it.deleted == null && it.contents == listOf("a", "b") }
            }
            library.stored.value.size shouldBe 2
        }

    @Test
    fun open_readsTheCodeAgain_andDeleteClosesTheSheet() =
        runTest(dispatcher) {
            val wifi = item("WIFI:S:Cafe;T:WPA;P:12345678;;", ContentType.WIFI, now)
            val vm = viewModel(FakeLibrary(listOf(wifi)))
            vm.uiState.test {
                vm.onEvent(LibraryEvent.Open(wifi))
                val open = awaitUntil { it.open != null }.open.shouldNotBeNull()
                open.reading.payload.shouldBeInstanceOf<Payload.Wifi>()

                vm.onEvent(LibraryEvent.Delete(wifi.id))
                awaitUntil { it.open == null && it.days?.isEmpty() == true }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun moreNeeded_loadsMore_onlyWhileThereIsMore() =
        runTest(dispatcher) {
            val library = FakeLibrary((1..150).map { item("$it", at = now.minusSeconds(it.toLong())) })
            val vm = viewModel(library)
            vm.uiState.test {
                awaitUntil { it.contents.size == 100 }

                vm.onEvent(LibraryEvent.MoreNeeded)
                awaitUntil { it.contents.size == 150 }

                vm.onEvent(LibraryEvent.MoreNeeded)
                testScheduler.runCurrent()
                expectNoEvents()
            }
            library.limits shouldBe listOf(100, 200)
        }
}
