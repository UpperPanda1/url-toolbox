package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.ui.state.ToggleableState.Indeterminate
import androidx.compose.ui.state.ToggleableState.Off
import androidx.compose.ui.state.ToggleableState.On
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import io.kotest.matchers.shouldBe
import org.junit.Test

class TagsDraftTest {
    private val tags = listOf("guests", "recipes", "wifi").mapIndexed { i, name -> TagInfo(Tag(i + 1L, name), 1) }

    /** Three items: all have "guests", one has "recipes", none "wifi". */
    private val draft = TagsDraft.of(tags, mapOf(1L to 3, 2L to 1), items = 3)

    private fun changes(draft: TagsDraft) = draft.add to draft.remove

    @Test
    fun aTagOnlySomeHave_isNeitherOnNorOff_andStaysAsItIsUnlessTapped() {
        draft.choices.map { it.now } shouldBe listOf(On, Indeterminate, Off)
        changes(draft) shouldBe (emptyList<String>() to emptySet())

        changes(draft.toggled("recipes")) shouldBe (listOf("recipes") to emptySet())
        changes(draft.toggled("recipes").toggled("recipes")) shouldBe (emptyList<String>() to setOf(2L))
    }

    @Test
    fun tickedAndUnticked_areTheOnlyChanges() {
        changes(draft.toggled("guests").toggled("wifi")) shouldBe (listOf("wifi") to setOf(1L))
        changes(draft.toggled("wifi").toggled("wifi")) shouldBe (emptyList<String>() to emptySet())
    }

    @Test
    fun enter_ticksATagThatIsThere_andPutsANewOneOnTop() {
        val entered =
            draft
                .typing("#WIFI")
                .entered()
                .typing("new one")
                .entered()

        entered.typed shouldBe ""
        entered.choices.map { it.name } shouldBe listOf("new one", "guests", "recipes", "wifi")
        changes(entered) shouldBe (listOf("new one", "wifi") to emptySet())
    }

    @Test
    fun aComma_endsATag_whileTypingGoesOn() {
        val typing = draft.typing("a, b, c")

        typing.typed shouldBe "c"
        typing.choices.take(2).map { it.name } shouldBe listOf("a", "b")
        draft.typing(",").typed shouldBe ""
    }

    /** Someone who types a tag and taps Done at once means that tag, too. */
    @Test
    fun whatStillStandsInTheField_counts() {
        changes(draft.typing("late")) shouldBe (listOf("late") to emptySet())
        changes(draft.typing("  ")) shouldBe (emptyList<String>() to emptySet())
    }

    @Test
    fun aNewTagUntickedAgain_isNotMade() {
        changes(draft.typing("oops").entered().toggled("oops")) shouldBe (emptyList<String>() to emptySet())
    }

    @Test
    fun checkName_isTheRuleOfTheRepository() {
        checkName(" WORK ", listOf("Work")) shouldBe NameCheck.Taken
        checkName(" \n", listOf("Work")) shouldBe NameCheck.Empty
        checkName("Works", listOf("Work")) shouldBe NameCheck.Fine
    }
}
