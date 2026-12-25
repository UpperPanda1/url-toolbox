package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.ui.state.ToggleableState
import io.github.upperpanda1.urltoolbox.core.data.cleanName
import io.github.upperpanda1.urltoolbox.core.data.sameName
import io.github.upperpanda1.urltoolbox.core.data.tagNames
import io.github.upperpanda1.urltoolbox.core.model.TagInfo

/**
 * One tag to tick.
 *
 * @property id null for one that doesn't exist yet.
 * @property was what the items had before; `Indeterminate` when only some of them have the tag.
 */
data class TagChoice(
    val id: Long?,
    val name: String,
    val was: ToggleableState,
    val now: ToggleableState = was,
)

/** What the tags dialog holds until Done (ui-build-plan.md §9.4). */
data class TagsDraft(
    val choices: List<TagChoice>,
    val typed: String = "",
) {
    /** The names of the tags to give, with what still stands in the field. */
    val add: List<String> get() = entered().choices.filter { it.turned(ToggleableState.On) }.map { it.name }

    val remove: Set<Long>
        get() =
            entered()
                .choices
                .filter { it.turned(ToggleableState.Off) }
                .mapNotNull { it.id }
                .toSet()

    fun toggled(name: String): TagsDraft =
        copy(
            choices =
                choices.map {
                    val next = if (it.now == ToggleableState.On) ToggleableState.Off else ToggleableState.On
                    if (it.name == name) it.copy(now = next) else it
                },
        )

    /** A comma ends a tag, as Enter does. */
    fun typing(text: String): TagsDraft {
        val names = text.substringBeforeLast(',', missingDelimiterValue = "")
        return if (names.isEmpty()) {
            copy(typed = text.removePrefix(","))
        } else {
            copy(typed = names).entered().copy(typed = text.substringAfterLast(',').trimStart())
        }
    }

    /** What was typed becomes ticked rows: those that are there already, or new ones on top. */
    fun entered(): TagsDraft {
        val names = tagNames(typed)
        val known =
            choices.map { row ->
                if (names.any { sameName(it, row.name) }) row.copy(now = ToggleableState.On) else row
            }
        val new = names.filter { name -> choices.none { sameName(it.name, name) } }
        return TagsDraft(new.map { TagChoice(null, it, ToggleableState.Off, ToggleableState.On) } + known)
    }

    private fun TagChoice.turned(to: ToggleableState) = now == to && was != to

    companion object {
        /** @param given how many of the [items] have each tag, by its id. */
        fun of(
            tags: List<TagInfo>,
            given: Map<Long, Int>,
            items: Int,
        ) = TagsDraft(
            tags.map { info ->
                val count = given[info.tag.id] ?: 0
                val was =
                    when (count) {
                        0 -> ToggleableState.Off
                        items -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    }
                TagChoice(info.tag.id, info.tag.name, was)
            },
        )
    }
}

/** Whether [typed] can be the name of something next to [others]. */
internal enum class NameCheck { Fine, Empty, Taken }

internal fun checkName(
    typed: String,
    others: List<String>,
): NameCheck {
    val name = cleanName(typed)
    return when {
        name.isEmpty() -> NameCheck.Empty
        others.any { sameName(it, name) } -> NameCheck.Taken
        else -> NameCheck.Fine
    }
}
