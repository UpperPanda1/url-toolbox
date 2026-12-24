package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** An item the person hasn't kept: no favourite, folder, title, note, colour label or tag (data-model.md §5). */
private const val UNKEPT =
    "isFavorite = 0 AND folderId IS NULL AND title IS NULL AND note IS NULL AND colorLabel IS NULL " +
        "AND id NOT IN (SELECT itemId FROM LibraryItemTag)"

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

    /** The newest link that [provider] made for [longUrl] with an ending of its own choosing. */
    @Query(
        "SELECT * FROM LibraryItem WHERE kind = 'SHORT_LINK' AND provider = :provider AND longUrl = :longUrl " +
            "AND alias IS NULL ORDER BY createdAt DESC, id DESC LIMIT 1",
    )
    suspend fun findShortLink(
        provider: String,
        longUrl: String,
    ): LibraryItemEntity?

    /**
     * Saves a short link. A service may give out the same one again; then the item moves to the top instead of
     * appearing twice, and what the person added to it stays.
     */
    @Transaction
    suspend fun recordShortLink(link: LibraryItemEntity): LibraryItemEntity {
        val earlier = find(link.kind, link.content) ?: return link.copy(id = insert(link))
        return earlier
            .copy(
                finalUrl = link.finalUrl,
                verdict = link.verdict,
                provider = link.provider,
                longUrl = link.longUrl,
                alias = link.alias,
                updatedAt = link.updatedAt,
            ).also { update(it) }
    }

    /**
     * Saves a QR code the person made. The same text again is the same code, perhaps with another look: it moves to
     * the top, and what the person added to it stays.
     */
    @Transaction
    suspend fun recordMadeCode(code: LibraryItemEntity): LibraryItemEntity {
        val earlier = find(code.kind, code.content) ?: return code.copy(id = insert(code))
        return earlier
            .copy(
                contentType = code.contentType,
                verdict = code.verdict,
                styleJson = code.styleJson,
                updatedAt = code.updatedAt,
            ).also { update(it) }
    }

    /** Items of every kind, the most recently scanned (or rescanned) first. */
    @Query("SELECT * FROM LibraryItem ORDER BY updatedAt DESC, id DESC LIMIT :limit")
    fun newest(limit: Int): Flow<List<LibraryItemEntity>>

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
        "DELETE FROM LibraryItem WHERE kind = :kind AND updatedAt < :before AND $UNKEPT",
    )
    suspend fun deleteUnkept(
        kind: String,
        before: Long,
    ): Int

    /** How many items of [kind] [deleteUnkept] would delete when none is too recent. */
    @Query("SELECT COUNT(*) FROM LibraryItem WHERE kind = :kind AND $UNKEPT")
    fun countUnkept(kind: String): Flow<Int>

    @Query("DELETE FROM LibraryItem WHERE id = :id")
    suspend fun delete(id: Long): Int

    /** Deletes an item and returns it, so [putBack] can undo that; null when there is no such item. */
    @Transaction
    suspend fun take(id: Long): LibraryItemEntity? = get(id)?.also { delete(id) }

    /**
     * Undoes [take]. When the same text was scanned again in the meantime, the two become one item again: the
     * new scan's result, everything the person had added, and both counts.
     */
    @Transaction
    suspend fun putBack(item: LibraryItemEntity) {
        val since = find(item.kind, item.content)
        if (since == null) {
            insert(item)
        } else {
            delete(since.id)
            insert(
                item.copy(
                    contentType = since.contentType,
                    format = since.format,
                    cleanedUrl = since.cleanedUrl,
                    verdict = since.verdict,
                    source = since.source,
                    styleJson = since.styleJson,
                    scanCount = item.scanCount + since.scanCount,
                    updatedAt = since.updatedAt,
                ),
            )
        }
    }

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
