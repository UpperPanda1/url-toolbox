package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryItemDao {
    @Insert
    suspend fun insert(item: LibraryItemEntity): Long

    @Update
    suspend fun update(item: LibraryItemEntity)

    @Query("SELECT * FROM LibraryItem WHERE id = :id")
    suspend fun get(id: Long): LibraryItemEntity?

    /** The item a new scan duplicates: same text, same kind (data-model.md §4). */
    @Query("SELECT * FROM LibraryItem WHERE kind = :kind AND content = :content ORDER BY id LIMIT 1")
    suspend fun find(
        kind: String,
        content: String,
    ): LibraryItemEntity?

    /**
     * Saves a scan, or counts it again when the same text was scanned before. On a repeat the engine's
     * snapshot (type, format, cleaned link, verdict, source) is refreshed, since the rules may have
     * changed; what the person added (title, folder, note, favourite) stays.
     */
    @Transaction
    suspend fun recordScan(scan: LibraryItemEntity): LibraryItemEntity {
        val earlier = find(scan.kind, scan.content)
        return if (earlier == null) {
            scan.copy(id = insert(scan))
        } else {
            earlier
                .copy(
                    contentType = scan.contentType,
                    format = scan.format,
                    cleanedUrl = scan.cleanedUrl,
                    verdict = scan.verdict,
                    source = scan.source,
                    scanCount = earlier.scanCount + 1,
                    updatedAt = scan.updatedAt,
                ).also { update(it) }
        }
    }

    /** Most recently scanned (or rescanned) first. */
    @Query("SELECT * FROM LibraryItem WHERE kind = :kind ORDER BY updatedAt DESC, id DESC LIMIT :limit")
    fun newest(
        kind: String,
        limit: Int,
    ): Flow<List<LibraryItemEntity>>

    /** [match] is an FTS4 query; build it with [FtsQuery.of], never from raw input. */
    @Query(
        "SELECT LibraryItem.* FROM LibraryItem JOIN LibraryItemFts ON LibraryItem.id = LibraryItemFts.rowid " +
            "WHERE LibraryItemFts MATCH :match ORDER BY LibraryItem.updatedAt DESC, LibraryItem.id DESC LIMIT :limit",
    )
    fun search(
        match: String,
        limit: Int,
    ): Flow<List<LibraryItemEntity>>

    /**
     * Deletes items of [kind] last scanned before [before] that the person hasn't kept: kept means a
     * favourite, in a folder, tagged, or given a title, note or colour label. Returns how many went.
     */
    @Query(
        "DELETE FROM LibraryItem WHERE kind = :kind AND updatedAt < :before AND isFavorite = 0 " +
            "AND folderId IS NULL AND title IS NULL AND note IS NULL AND colorLabel IS NULL " +
            "AND id NOT IN (SELECT itemId FROM LibraryItemTag)",
    )
    suspend fun deleteUnkept(
        kind: String,
        before: Long,
    ): Int

    @Query("DELETE FROM LibraryItem WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("SELECT COUNT(*) FROM LibraryItem")
    suspend fun count(): Int
}

@Dao
interface FolderDao {
    @Insert
    suspend fun insert(folder: FolderEntity): Long

    @Delete
    suspend fun delete(folder: FolderEntity)

    @Query("SELECT * FROM Folder ORDER BY sortOrder, name")
    fun all(): Flow<List<FolderEntity>>
}

@Dao
interface TagDao {
    @Insert
    suspend fun insert(tag: TagEntity): Long

    @Delete
    suspend fun delete(tag: TagEntity)

    @Insert
    suspend fun link(link: LibraryItemTagEntity)

    @Query("SELECT Tag.* FROM Tag JOIN LibraryItemTag ON Tag.id = LibraryItemTag.tagId WHERE itemId = :itemId")
    suspend fun tagsOf(itemId: Long): List<TagEntity>
}
