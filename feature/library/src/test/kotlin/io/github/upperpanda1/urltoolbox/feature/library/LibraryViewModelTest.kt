package io.github.upperpanda1.urltoolbox.feature.library

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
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
        LibraryParts(library, clock = Clock.fixed(now, ZoneOffset.UTC)).viewModel(dispatcher)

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
                awaitItem().ready shouldBe false
                awaitItem().let { it.ready to it.nothingYet } shouldBe (true to true)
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
                val deleted = awaitUntil { it.message != null && it.contents == listOf("b") }
                deleted.message?.what shouldBe Happened.Deleted(1)

                vm.onEvent(LibraryEvent.Undo)
                vm.onEvent(LibraryEvent.Undo)
                awaitUntil { it.message == null && it.contents == listOf("a", "b") }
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
                awaitUntil { it.open == null && it.nothingYet }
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

    /** Every letter would be a question to the database, and an old answer could come last. */
    @Test
    fun typing_asksOnceItPauses_andEmptyingTheFieldAtOnce() =
        runTest(dispatcher) {
            val library = FakeLibrary(listOf(item("lemon", at = now), item("lime", at = now)))
            val vm = viewModel(library)
            vm.uiState.test {
                awaitUntil { it.contents.size == 2 }
                for (typed in listOf("l", "le", "lem")) {
                    vm.onEvent(LibraryEvent.Typed(typed))
                    testScheduler.advanceTimeBy(100)
                }
                awaitUntil { it.contents == listOf("lemon") && it.answers == "lem" }
                library.searches shouldBe listOf("lem")

                vm.onEvent(LibraryEvent.Typed(""))
                testScheduler.runCurrent()
                expectMostRecentItem().contents.size shouldBe 2
            }
        }

    /** What stands in the search field waits there; it must not thin out a folder. */
    @Test
    fun aSearch_doesNotReachIntoAFolder_andIsThereAgainAfterwards() =
        runTest(dispatcher) {
            val work = Folder(1, "Work")
            val wifi = item("WIFI:S:Cafe;T:WPA;P:lemon;;", ContentType.WIFI, now).copy(folder = work)
            val library = FakeLibrary(listOf(wifi, item("lemon", at = now)))
            val vm = LibraryParts(library, FakeOrganise(library, listOf(work))).viewModel(dispatcher)
            vm.uiState.test {
                vm.onEvent(LibraryEvent.Typed("lemon"))
                awaitUntil { it.contents == listOf("lemon") }
                vm.onEvent(LibraryEvent.WordChosen(LibraryWord.FOLDERS))
                vm.onEvent(LibraryEvent.PlaceOpened(Place.InFolder(1)))
                val row =
                    awaitUntil {
                        it.opened != null &&
                            it.contents ==
                            listOf(
                                wifi.content,
                            )
                    }.days!!.single().rows.single()
                row.why shouldBe WhyFound.Shown

                vm.onEvent(LibraryEvent.WordChosen(LibraryWord.ALL))
                awaitUntil { it.typed == "lemon" && it.contents == listOf("lemon") }
                cancelAndIgnoreRemainingEvents()
            }
        }

    /** Even when a whole page of hits is left out, scrolling on goes by what the database gave. */
    @Test
    fun hitsThatAreLeftOut_stillCountForLoadingMore() =
        runTest(dispatcher) {
            val hidden =
                (1..60).map {
                    item(
                        "WIFI:S:n$it;T:WPA;P:lemon;;",
                        ContentType.WIFI,
                        now.minusSeconds(it.toLong()),
                    )
                }
            val shown = (1..60).map { item("lemon $it", at = now.minusSeconds(100L + it)) }
            val library = FakeLibrary(hidden + shown)
            val vm = viewModel(library)
            vm.uiState.test {
                vm.onEvent(LibraryEvent.Typed("lemon"))
                awaitUntil { it.answers == "lemon" && it.contents.size == 40 }
                vm.onEvent(LibraryEvent.MoreNeeded)
                awaitUntil { it.contents.size == 60 }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theKindOnShow_isEverythingAgain_whenItsLastItemGoes() =
        runTest(dispatcher) {
            val short = shortLink(at = now)
            val library = FakeLibrary(listOf(item("a", at = now), short))
            val vm = viewModel(library)
            vm.uiState.test {
                vm.onEvent(LibraryEvent.KindChosen(ItemKind.SHORT_LINK))
                awaitUntil { it.kind == ItemKind.SHORT_LINK && it.contents == listOf(short.content) }
                vm.onEvent(LibraryEvent.Delete(short.id))
                awaitUntil { it.kind == null && it.contents == listOf("a") }
                cancelAndIgnoreRemainingEvents()
            }
        }
}
