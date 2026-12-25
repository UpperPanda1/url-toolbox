package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.database.FtsQuery
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.database.OrganisedItem
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Takes back what was just done. Holds what that needs, so the database's own types stay in this module. */
fun interface Undo {
    /** False when the phone couldn't store it; then nothing has changed. */
    suspend fun undo(): Boolean
}

/** What came of deleting items. */
sealed interface DeleteResult {
    /** @property count how many there were to delete. */
    data class Done(
        val count: Int,
        val undo: Undo,
    ) : DeleteResult

    /** They were gone already, as after a double tap. */
    data object NothingThere : DeleteResult

    /** The phone couldn't store it. Nothing was deleted. */
    data object Failed : DeleteResult
}

/** A part of the library to look at. */
sealed interface Place {
    data object All : Place

    /** Not what is in the folders inside it. */
    data class InFolder(
        val id: Long,
    ) : Place

    /** What is in no folder. */
    data object Unsorted : Place

    data class WithTag(
        val id: Long,
    ) : Place
}

/**
 * What the Library tab shows and deletes. Apart from [LibraryRepository], whose users never look through the list.
 * Lists have the most recently scanned item first, and follow every change.
 */
interface LibraryBrowser {
    /** The kinds of item there are. */
    val kinds: Flow<Set<ItemKind>>

    /** @param kind null for every kind. */
    fun items(
        place: Place,
        kind: ItemKind? = null,
        limit: Int,
    ): Flow<List<SavedItem>>

    /**
     * Items that hold every word of [typed] by its beginning, or have a folder or tag whose name begins with it. That
     * includes a Wi-Fi network found by its password: the screen leaves those out.
     */
    fun search(
        typed: String,
        kind: ItemKind? = null,
        limit: Int,
    ): Flow<List<SavedItem>>

    suspend fun delete(ids: Set<Long>): DeleteResult
}

/** Names are compared here and not in SQL, where only the capitals of ASCII count as equal. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomLibraryBrowser(
    private val db: LibraryDatabase,
) : LibraryBrowser {
    private val items = db.items()
    private val folders = db.folders().infos()

    override val kinds: Flow<Set<ItemKind>> =
        items.kinds().map { names -> ItemKind.entries.filter { it.name in names }.toSet() }

    override fun items(
        place: Place,
        kind: ItemKind?,
        limit: Int,
    ): Flow<List<SavedItem>> =
        items
            .newest(
                limit,
                kind?.name,
                folderId = (place as? Place.InFolder)?.id,
                unsorted = place == Place.Unsorted,
                tagId = (place as? Place.WithTag)?.id,
            ).withFolders()

    override fun search(
        typed: String,
        kind: ItemKind?,
        limit: Int,
    ): Flow<List<SavedItem>> =
        combine(
            db.tags().watch().map { all -> all.filter { nameBegins(it.name, typed) }.map { it.id } },
            folders.map { all -> all.map { it.folder }.filter { nameBegins(it.name, typed) }.map { it.id } },
            ::Pair,
        ).distinctUntilChanged()
            .flatMapLatest { (tags, folders) ->
                val words = FtsQuery.of(typed) ?: FtsQuery.NOTHING
                items.search(words, tags.take(MAX_NAMES), folders.take(MAX_NAMES), limit, kind?.name)
            }.withFolders()

    override suspend fun delete(ids: Set<Long>): DeleteResult {
        val taken = db.stored { items.take(ids) } ?: return DeleteResult.Failed
        if (taken.isEmpty()) return DeleteResult.NothingThere
        return DeleteResult.Done(taken.size) { db.stored { items.putBack(taken) } != null }
    }

    private fun Flow<List<OrganisedItem>>.withFolders(): Flow<List<SavedItem>> =
        combine(folders) { found, folders -> found.map { it.toSavedItem(folders) } }

    private companion object {
        /** Before SQLite 3.32 a statement takes at most 999 values. */
        const val MAX_NAMES = 400
    }
}
