package io.github.upperpanda1.urltoolbox.core.model

/**
 * Where a library item is kept: one folder at most (Q3).
 *
 * @property parent the folder this one is in. That one is in none: there is one level.
 */
data class Folder(
    val id: Long,
    val name: String,
    val parent: Folder? = null,
)

/** What a library item is about. An item has any number of them. */
data class Tag(
    val id: Long,
    val name: String,
)

/**
 * The colour of a label (ui-build-plan.md §9.5). Stored by name: never rename an entry. No red, yellow or green, which
 * mean danger, careful and okay in this app.
 */
enum class LabelColor { PINK, PURPLE, BLUE, TEAL, BROWN }

/** @property items how many are in it, not counting those in its [folders]. */
data class FolderInfo(
    val folder: Folder,
    val items: Int,
    val folders: Int,
)

data class TagInfo(
    val tag: Tag,
    val items: Int,
)
