package io.github.upperpanda1.urltoolbox.feature.library.organise

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.feature.library.FakeLibrary
import io.github.upperpanda1.urltoolbox.feature.library.FakeOrganise
import io.github.upperpanda1.urltoolbox.feature.library.item
import io.github.upperpanda1.urltoolbox.feature.library.settingsInMemory
import io.github.upperpanda1.urltoolbox.feature.library.shortLink
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrganiseViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val a = item("a")
    private val b = shortLink()
    private val library = FakeLibrary(listOf(a, b))
    private val organise = FakeOrganise(library, listOf(Folder(1, "Work")), listOf(Tag(1, "wifi")))
    private val settings = settingsInMemory()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun ReceiveTurbine<OrganiseState?>.until(matches: (OrganiseState?) -> Boolean): OrganiseState? {
        var state = awaitItem()
        while (!matches(state)) state = awaitItem()
        return state
    }

    @Test
    fun eachChange_isSeenAtOnce() =
        runTest(dispatcher) {
            val vm = OrganiseViewModel(organise, settings)
            vm.uiState.test {
                vm.show(a.id)
                until { it?.item?.id == a.id }.shouldNotBeNull().folders.size shouldBe 1

                vm.onEvent(OrganiseEvent.Label("Office", LabelColor.TEAL))
                until { it?.item?.title == "Office" }?.item?.labelColor shouldBe LabelColor.TEAL
                vm.onEvent(OrganiseEvent.Move(1))
                until { it?.item?.folder?.name == "Work" }
                vm.onEvent(OrganiseEvent.MoveToNew("Trips"))
                until { it?.item?.folder?.name == "Trips" }.shouldNotBeNull().folders.size shouldBe 2
                vm.onEvent(OrganiseEvent.ChangeTags(listOf("wifi"), emptySet()))
                until { it?.item?.tags?.map { tag -> tag.name } == listOf("wifi") }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anotherItem_orADeletedOne() =
        runTest(dispatcher) {
            val vm = OrganiseViewModel(organise, settings)
            vm.uiState.test {
                vm.show(a.id)
                until { it?.item?.id == a.id }
                vm.show(b.id)
                until { it?.item?.id == b.id }
                library.delete(setOf(b.id))
                until { it == null }
                cancelAndIgnoreRemainingEvents()
            }
        }

    /** Only a scan with nothing set goes, and only when the reader chose so (data-model.md §5). */
    @Test
    fun whenAScanGoes_isSaid_untilItIsOrganised() =
        runTest(dispatcher) {
            val vm = OrganiseViewModel(organise, settings)
            vm.uiState.test {
                vm.show(a.id)
                until { it != null }?.goesAfterDays shouldBe null
                settings.setHistoryRetention(HistoryRetention.DAYS_30)
                until { it?.goesAfterDays == 30 }

                vm.onEvent(OrganiseEvent.Label("", LabelColor.PINK))
                until { it?.goesAfterDays == null }
                vm.onEvent(OrganiseEvent.Label("", null))
                until { it?.goesAfterDays == 30 }
                vm.onEvent(OrganiseEvent.ChangeTags(listOf("wifi"), emptySet()))
                until { it?.goesAfterDays == null }

                vm.show(b.id)
                until { it?.item?.id == b.id }?.goesAfterDays shouldBe null
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aFullPhone_isSaid_untilSomethingWorksOrAnotherItemShows() =
        runTest(dispatcher) {
            val vm = OrganiseViewModel(organise, settings)
            vm.uiState.test {
                vm.show(a.id)
                until { it != null }
                organise.full = true
                vm.onEvent(OrganiseEvent.Label("x", null))
                until { it?.failed == true }
                vm.onEvent(OrganiseEvent.MoveToNew("x"))
                testScheduler.runCurrent()
                vm.show(b.id)
                until { it?.item?.id == b.id && !it.failed }

                vm.onEvent(OrganiseEvent.Move(1))
                until { it?.failed == true }
                // The same card opened again starts afresh.
                vm.show(b.id)
                until { it?.failed == false }
                cancelAndIgnoreRemainingEvents()
            }
        }
}
