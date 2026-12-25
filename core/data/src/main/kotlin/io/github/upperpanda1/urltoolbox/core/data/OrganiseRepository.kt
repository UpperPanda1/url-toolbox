package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.upperpanda1.urltoolbox.core.database.FolderEntity
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.OrganisedItem
import io.github.upperpanda1.urltoolbox.core.database.TagEntity
import io.github.upperpanda1.urltoolbox.core.model.Folder
import io.github.upperpanda1.urltoolbox.core.model.FolderInfo
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Tag
import io.github.upperpanda1.urltoolbox.core.model.TagInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.time.Clock

/** What came of naming a folder or tag. */
sealed interface NameResult {
    data class Done(
        val id: Long,
    ) : NameResult

    /** Another one next to it has the name. */
    data object Taken : NameResult

    data object Empty : NameResult

    /** What was to be renamed, or the folder it was to go in, isn't there any more. */
    data object Gone : NameResult

    /** The phone couldn't store it: it is full, say. */
    data object Failed : NameResult
}

/**
 * Folders, tags and labels (data-model.md §2). Nothing here changes when an item was scanned or made, so it stays on
 * its day. What can't be stored, on a full phone say, isn't done at all: false, null or [NameResult.Failed].
 */
interface OrganiseRepository {
    /** By name, each followed by the folders in it. */
    val folders: Flow<List<FolderInfo>>

    /** How many items are in no folder. */
    val unsorted: Flow<Int>

    /** By name. */
    val tags: Flow<List<TagInfo>>

    /** One item with its folder and tags; null once it is deleted. */
    fun item(id: Long): Flow<SavedItem?>

    /** @param parentId the folder it goes in. That one must be in none itself. */
    suspend fun createFolder(
        name: String,
        parentId: Long? = null,
    ): NameResult

    suspend fun renameFolder(
        id: Long,
        name: String,
    ): NameResult

    /** Deletes the folders in it, too. The items stay, in no folder. */
    suspend fun deleteFolder(id: Long): Boolean

    suspend fun renameTag(
        id: Long,
        name: String,
    ): NameResult

    /** The items stay, without it. */
    suspend fun deleteTag(id: Long): Boolean

    /** An empty [title] is none. */
    suspend fun setLabel(
        id: Long,
        title: String,
        color: LabelColor?,
    ): Boolean

    /** @param folderId null, or a folder that is gone, for no folder. */
    suspend fun move(
        ids: Set<Long>,
        folderId: Long?,
    ): Undo?

    /** @param add names of tags; those that don't exist yet are made. */
    suspend fun changeTags(
        ids: Set<Long>,
        add: List<String>,
        remove: Set<Long>,
    ): Undo?
}

class RoomOrganiseRepository(
    private val db: LibraryDatabase,
    private val clock: Clock,
) : OrganiseRepository {
    private val items = db.items()
    private val folderDao = db.folders()
    private val tagDao = db.tags()

    override val folders: Flow<List<FolderInfo>> =
        folderDao.counts().map { counts ->
            val collator = Collator.getInstance()
            val byName = counts.sortedWith(compareBy(collator) { it.folder.name })
            byName.filter { it.folder.parentId == null }.flatMap { top ->
                val parent = Folder(top.folder.id, top.folder.name)
                listOf(FolderInfo(parent, top.items, top.folders)) +
                    byName.filter { it.folder.parentId == parent.id }.map {
                        FolderInfo(Folder(it.folder.id, it.folder.name, parent), it.items, it.folders)
                    }
            }
        }

    override val unsorted: Flow<Int> = folderDao.countUnsorted()

    override val tags: Flow<List<TagInfo>> =
        tagDao.counts().map { counts ->
            counts
                .sortedWith(
                    compareBy(Collator.getInstance()) { it.tag.name },
                ).map { TagInfo(it.tag.toTag(), it.items) }
        }

    override fun item(id: Long): Flow<SavedItem?> =
        combine(items.watch(id), folders) { item, folders -> item?.toSavedItem(folders) }

    override suspend fun createFolder(
        name: String,
        parentId: Long?,
    ): NameResult =
        naming(name) { clean ->
            val all = folderDao.all()
            when {
                parentId != null && all.none { it.id == parentId && it.parentId == null } -> NameResult.Gone
                all.any { it.parentId == parentId && sameName(it.name, clean) } -> NameResult.Taken
                else ->
                    NameResult.Done(
                        folderDao.insert(FolderEntity(name = clean, parentId = parentId, createdAt = clock.millis())),
                    )
            }
        }

    override suspend fun renameFolder(
        id: Long,
        name: String,
    ): NameResult =
        naming(name) { clean ->
            val all = folderDao.all()
            val folder = all.firstOrNull { it.id == id } ?: return@naming NameResult.Gone
            if (all.any { it.id != id && it.parentId == folder.parentId && sameName(it.name, clean) }) {
                NameResult.Taken
            } else {
                folderDao.rename(id, clean)
                NameResult.Done(id)
            }
        }

    override suspend fun deleteFolder(id: Long): Boolean = stored { folderDao.delete(id) } != null

    override suspend fun renameTag(
        id: Long,
        name: String,
    ): NameResult =
        naming(name) { clean ->
            val all = tagDao.all()
            when {
                all.none { it.id == id } -> NameResult.Gone
                all.any { it.id != id && sameName(it.name, clean) } -> NameResult.Taken
                else -> {
                    tagDao.rename(id, clean)
                    NameResult.Done(id)
                }
            }
        }

    override suspend fun deleteTag(id: Long): Boolean = stored { tagDao.delete(id) } != null

    override suspend fun setLabel(
        id: Long,
        title: String,
        color: LabelColor?,
    ): Boolean = stored { items.setLabel(id, cleanName(title).ifEmpty { null }, color?.name) } != null

    override suspend fun move(
        ids: Set<Long>,
        folderId: Long?,
    ): Undo? =
        stored {
            val before = ids.mapNotNull { items.get(it) }.associate { it.id to it.folderId }
            val target = folderId?.ifStillThere()
            before.keys.forEach { items.setFolder(it, target) }
            Undo { stored { before.forEach { (id, folder) -> items.setFolder(id, folder?.ifStillThere()) } } }
        }

    override suspend fun changeTags(
        ids: Set<Long>,
        add: List<String>,
        remove: Set<Long>,
    ): Undo? =
        stored {
            val known = tagDao.all()
            val made = mutableListOf<Long>()
            val added =
                add.map(::cleanName).filter { it.isNotEmpty() }.map { name ->
                    known.firstOrNull { sameName(it.name, name) }?.id
                        ?: tagDao.insert(TagEntity(name = name)).also { made += it }
                }
            val before = ids.filter { items.get(it) != null }.associateWith { items.tagIdsOf(it).toSet() }
            before.keys.forEach { id ->
                (remove - added.toSet()).forEach { items.unlink(id, it) }
                added.forEach { items.link(id, it) }
            }
            Undo { stored { putTagsBack(before, added.toSet(), remove, made) } }
        }

    /** Only what was changed goes back, so a tag given since stays. Tags made for this go when nothing else has them. */
    private suspend fun putTagsBack(
        before: Map<Long, Set<Long>>,
        added: Set<Long>,
        removed: Set<Long>,
        made: List<Long>,
    ) {
        before.filterKeys { items.get(it) != null }.forEach { (id, tags) ->
            (added - tags).forEach { items.unlink(id, it) }
            (removed intersect tags).forEach { items.link(id, it) }
        }
        made.forEach { tagDao.deleteIfUnused(it) }
    }

    private suspend fun Long.ifStillThere(): Long? = takeIf { items.countFolders(it) > 0 }

    private suspend fun naming(
        name: String,
        change: suspend (String) -> NameResult,
    ): NameResult {
        val clean = cleanName(name).ifEmpty { return NameResult.Empty }
        return stored { change(clean) } ?: NameResult.Failed
    }

    /** All of [change] or nothing; null when the phone can't store it. */
    private suspend fun <T : Any> stored(change: suspend () -> T): T? =
        try {
            db.withWriteTransaction { change() }
        } catch (_: SQLException) {
            null
        }
}

/** @param folders all of them, because the database's answer lacks the name of the folder a folder is in. */
internal fun OrganisedItem.toSavedItem(folders: List<FolderInfo>): SavedItem =
    item.toSavedItem().copy(
        folder =
            folder?.let { stored ->
                folders.firstOrNull { it.folder.id == stored.id }?.folder ?: stored.toFolder()
            },
        tags = tags.map { it.toTag() }.sortedWith(compareBy(Collator.getInstance()) { it.name }),
    )

private fun FolderEntity.toFolder() = Folder(id, name)

private fun TagEntity.toTag() = Tag(id, name)
