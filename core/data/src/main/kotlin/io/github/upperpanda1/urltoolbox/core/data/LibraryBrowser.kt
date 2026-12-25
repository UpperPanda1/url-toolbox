package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.database.LibraryItemDao
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Takes back what was just done. Holds what that needs, so the database's own types stay in this module. */
fun interface Undo {
    suspend fun undo()
}

/** What the Library tab shows and deletes. Apart from [LibraryRepository], whose users never look through the list. */
interface LibraryBrowser {
    /** Items of every kind, the most recently scanned first, updated after every change. */
    fun recent(limit: Int = RECENT_LIMIT): Flow<List<SavedItem>>

    /** Deletes the items that are still there; null when none is. */
    suspend fun delete(ids: Set<Long>): Undo?

    companion object {
        const val RECENT_LIMIT = 50
    }
}

class RoomLibraryBrowser(
    private val items: LibraryItemDao,
) : LibraryBrowser {
    override fun recent(limit: Int): Flow<List<SavedItem>> =
        items.newest(limit).map { rows -> rows.map { it.toSavedItem() } }

    override suspend fun delete(ids: Set<Long>): Undo? {
        val taken = items.take(ids)
        return if (taken.isEmpty()) null else Undo { items.putBack(taken) }
    }
}
