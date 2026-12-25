package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** @property items those directly in it; [folders] have their own. */
data class FolderCount(
    @Embedded val folder: FolderEntity,
    val items: Int,
    val folders: Int,
)

data class TagCount(
    @Embedded val tag: TagEntity,
    val items: Int,
)

/** Names are compared by the caller, in the same transaction: SQLite's NOCASE knows ASCII letters only. */
@Dao
interface FolderDao {
    @Insert
    suspend fun insert(folder: FolderEntity): Long

    @Query("SELECT * FROM Folder")
    suspend fun all(): List<FolderEntity>

    @Query("UPDATE Folder SET name = :name WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
    )

    /** Deletes the folders in it, too. What was in them is in no folder afterwards. */
    @Query("DELETE FROM Folder WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        "SELECT Folder.*, (SELECT COUNT(*) FROM LibraryItem WHERE folderId = Folder.id) AS items, " +
            "(SELECT COUNT(*) FROM Folder AS Inside WHERE Inside.parentId = Folder.id) AS folders FROM Folder",
    )
    fun counts(): Flow<List<FolderCount>>

    @Query("SELECT COUNT(*) FROM LibraryItem WHERE folderId IS NULL")
    fun countUnsorted(): Flow<Int>
}

@Dao
interface TagDao {
    @Insert
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM Tag")
    suspend fun all(): List<TagEntity>

    @Query("SELECT * FROM Tag")
    fun watch(): Flow<List<TagEntity>>

    @Query("UPDATE Tag SET name = :name WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
    )

    @Query("DELETE FROM Tag WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM Tag WHERE id = :id AND id NOT IN (SELECT tagId FROM LibraryItemTag)")
    suspend fun deleteIfUnused(id: Long)

    @Query("SELECT Tag.*, (SELECT COUNT(*) FROM LibraryItemTag WHERE tagId = Tag.id) AS items FROM Tag")
    fun counts(): Flow<List<TagCount>>
}
