package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.NameResult
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.Undo
import io.github.upperpanda1.urltoolbox.core.data.cleanName
import io.github.upperpanda1.urltoolbox.core.data.sameName
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Folders and tags in memory, on the items of [library]. The rules for names are tested with the real one. */
class FakeOrganise(
    private val library: FakeLibrary,
    folders: List<Folder> = emptyList(),
    tags: List<Tag> = emptyList(),
) : OrganiseRepository {
    val allFolders = MutableStateFlow(folders)
    val allTags = MutableStateFlow(tags)

    /** Every change fails, as on a full phone. */
    var full = false
    private var nextId = 100L

    override val folders: Flow<List<FolderInfo>> =
        combine(allFolders, library.stored) { folders, items ->
            folders
                .filter { it.parent == null }
                .sortedBy { it.name }
                .flatMap { top ->
                    listOf(top) + folders.filter { it.parent?.id == top.id }.sortedBy { it.name }
                }.map { folder ->
                    FolderInfo(
                        folder,
                        items.count { it.folder?.id == folder.id },
                        folders.count {
                            it.parent?.id ==
                                folder.id
                        },
                    )
                }
        }

    override val unsorted: Flow<Int> = library.stored.map { items -> items.count { it.folder == null } }

    override val tags: Flow<List<TagInfo>> =
        combine(allTags, library.stored) { tags, items ->
            tags.sortedBy { it.name }.map { tag -> TagInfo(tag, items.count { tag in it.tags }) }
        }

    override fun item(id: Long): Flow<SavedItem?> = library.stored.map { items -> items.firstOrNull { it.id == id } }

    override suspend fun createFolder(
        name: String,
        parentId: Long?,
    ): NameResult {
        if (full) return NameResult.Failed
        val folder = Folder(nextId++, cleanName(name), allFolders.value.firstOrNull { it.id == parentId })
        allFolders.update { it + folder }
        return NameResult.Done(folder.id)
    }

    override suspend fun renameFolder(
        id: Long,
        name: String,
    ): NameResult {
        if (full) return NameResult.Failed
        allFolders.update { all -> all.map { if (it.id == id) it.copy(name = cleanName(name)) else it } }
        library.change({ it.folder?.id == id }) { it.copy(folder = it.folder?.copy(name = cleanName(name))) }
        return NameResult.Done(id)
    }

    override suspend fun deleteFolder(id: Long): Boolean {
        if (full) return false
        allFolders.update { all -> all.filterNot { it.id == id || it.parent?.id == id } }
        library.change({ it.folder?.id == id || it.folder?.parent?.id == id }) { it.copy(folder = null) }
        return true
    }

    override suspend fun renameTag(
        id: Long,
        name: String,
    ): NameResult {
        if (full) return NameResult.Failed
        val renamed = Tag(id, cleanName(name))
        allTags.update { all -> all.map { if (it.id == id) renamed else it } }
        library.change({ true }) { item -> item.copy(tags = item.tags.map { if (it.id == id) renamed else it }) }
        return NameResult.Done(id)
    }

    override suspend fun deleteTag(id: Long): Boolean {
        if (full) return false
        allTags.update { all -> all.filterNot { it.id == id } }
        library.change({ true }) { item -> item.copy(tags = item.tags.filterNot { it.id == id }) }
        return true
    }

    override suspend fun setLabel(
        id: Long,
        title: String,
        color: LabelColor?,
    ): Boolean {
        if (full) return false
        library.change({ it.id == id }) { it.copy(title = cleanName(title).ifEmpty { null }, labelColor = color) }
        return true
    }

    override suspend fun move(
        ids: Set<Long>,
        folderId: Long?,
    ): Undo? =
        changing(ids) {
            library.change({ it.id in ids }) { item ->
                item.copy(folder = allFolders.value.firstOrNull { it.id == folderId })
            }
        }

    override suspend fun changeTags(
        ids: Set<Long>,
        add: List<String>,
        remove: Set<Long>,
    ): Undo? =
        changing(ids) {
            val given =
                add.map { name ->
                    allTags.value.firstOrNull { sameName(it.name, name) }
                        ?: Tag(nextId++, name).also { tag -> allTags.update { it + tag } }
                }
            library.change({ it.id in ids }) { item ->
                item.copy(tags = (item.tags.filterNot { it.id in remove } + given).distinct().sortedBy { it.name })
            }
        }

    private fun changing(
        ids: Set<Long>,
        change: () -> Unit,
    ): Undo? {
        if (full) return null
        val before = library.stored.value.filter { it.id in ids }
        change()
        return Undo {
            library.change({ it.id in ids }) { item -> before.first { it.id == item.id } }
            true
        }
    }
}
