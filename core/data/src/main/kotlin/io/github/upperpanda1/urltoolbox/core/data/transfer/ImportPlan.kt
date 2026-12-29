package io.github.upperpanda1.urltoolbox.core.data.transfer

import io.github.upperpanda1.urltoolbox.core.data.nameKey
import io.github.upperpanda1.urltoolbox.core.database.FolderEntity
import io.github.upperpanda1.urltoolbox.core.database.OrganisedItem
import io.github.upperpanda1.urltoolbox.core.database.TagEntity
import io.github.upperpanda1.urltoolbox.core.model.ItemKind

/** What there is to import. [folders] and [tags] are all of them, those of the [entries], too, each once. */
internal class Contents(
    val folders: List<List<String>>,
    val tags: List<String>,
    val entries: List<Entry>,
) {
    /** How many folders and tags aren't on a phone that has these. */
    fun newNames(
        foldersHere: List<FolderEntity>,
        tagsHere: List<TagEntity>,
    ): Int {
        val paths =
            foldersHere
                .paths()
                .values
                .map { it.map(::nameKey) }
                .toSet()
        val names = tagsHere.map { nameKey(it.name) }.toSet()
        return folders.count { it.map(::nameKey) !in paths } + tags.count { nameKey(it) !in names }
    }

    companion object {
        /** @param entries joined already. */
        fun of(
            file: LibraryFile,
            entries: List<Entry>,
        ): Contents {
            val paths = file.folders.mapNotNull { it.toPath() } + entries.mapNotNull { it.folder }
            return Contents(
                // With the folder a folder is in, which may be named nowhere else.
                paths.flatMap { listOf(it.take(1), it) }.distinctBy { it.map(::nameKey) },
                (file.tags.toNames() + entries.flatMap { it.tags }).distinctBy(::nameKey),
                entries,
            )
        }
    }
}

/** Each folder's name, after the name of the folder it is in, if any. */
internal fun List<FolderEntity>.paths(): Map<Long, List<String>> {
    val names = associate { it.id to it.name }
    return associate { it.id to listOfNotNull(names[it.parentId], it.name) }
}

/** What an import would do now. */
internal class Plan(
    val added: List<Entry>,
    val known: List<Known>,
    val expired: Int,
) {
    val completed: Int = known.count { it.isCompleted }
}

/** An entry that is here already, with the tags it has and the item here lacks. */
internal data class Known(
    val here: OrganisedItem,
    val entry: Entry,
    val newTags: List<String>,
) {
    /** Whether the person would see a difference. A higher count alone isn't worth a word. */
    val isCompleted: Boolean =
        newTags.isNotEmpty() ||
            (here.item.title == null && entry.item.title != null) ||
            (here.item.colorLabel == null && entry.item.colorLabel != null) ||
            (here.item.folderId == null && entry.folder != null) ||
            here.item.completedWith(entry.item).verdict != here.item.verdict
}

private fun Entry.knownAs(here: OrganisedItem): Known {
    val tagsHere = here.tags.map { nameKey(it.name) }.toSet()
    return Known(here, this, tags.filter { nameKey(it) !in tagsHere })
}

/** @param cutoff scans last seen before it are deleted at the app's next start, unless the person kept them. */
internal fun List<Entry>.plannedFor(
    library: List<OrganisedItem>,
    cutoff: Long?,
): Plan {
    val here = library.associateBy { it.item.identity }
    val (known, unknown) = partition { it.item.identity in here }
    val (expired, added) = unknown.partition { cutoff != null && it.isScanBefore(cutoff) && !it.isKept() }
    return Plan(added, known.map { it.knownAs(here.getValue(it.item.identity)) }, expired.size)
}

private fun Entry.isScanBefore(cutoff: Long) = item.kind == ItemKind.SCAN.name && item.updatedAt < cutoff

/** As the library counts it, whose favourites and notes no file has. */
private fun Entry.isKept() = item.title != null || item.colorLabel != null || folder != null || tags.isNotEmpty()
