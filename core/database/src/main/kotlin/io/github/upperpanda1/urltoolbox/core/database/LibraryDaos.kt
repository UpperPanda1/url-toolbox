package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Junction
import androidx.room3.Query
import androidx.room3.Relation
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

    @Transaction
    @Query("SELECT * FROM LibraryItem WHERE id = :id")
    fun watch(id: Long): Flow<OrganisedItem?>

    /** Neither this nor [setFolder] touches `updatedAt`: an item stays on the day it was scanned or made. */
    @Query("UPDATE LibraryItem SET title = :title, colorLabel = :color WHERE id = :id")
    suspend fun setLabel(
        id: Long,
        title: String?,
        color: String?,
    )

    @Query("UPDATE LibraryItem SET folderId = :folderId WHERE id = :id")
    suspend fun setFolder(
        id: Long,
        folderId: Long?,
    )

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

    /** Saves a link that was looked at. The same one again moves to the top, and what the person added to it stays. */
    @Transaction
    suspend fun recordLink(link: LibraryItemEntity): LibraryItemEntity {
        val earlier = find(link.kind, link.content) ?: return link.copy(id = insert(link))
        return earlier
            .copy(contentType = link.contentType, verdict = link.verdict, updatedAt = link.updatedAt)
            .also { update(it) }
    }

    /** The item with this text or, of a scan, this cleaned link; a link that was kept comes first. */
    @Query(
        "SELECT id, verdict FROM LibraryItem WHERE content = :link OR (kind = 'SCAN' AND cleanedUrl = :link) " +
            "ORDER BY kind = 'LINK' DESC, id LIMIT 1",
    )
    fun watchLink(link: String): Flow<JudgedItem?>

    /** Gives a kept or scanned link this [verdict] if the one it has is among [milder]. */
    @Query(
        "UPDATE LibraryItem SET verdict = :verdict WHERE verdict IN (:milder) AND " +
            "((kind IN ('LINK', 'SCAN') AND content = :link) OR (kind = 'SCAN' AND cleanedUrl = :link))",
    )
    suspend fun warn(
        link: String,
        verdict: String,
        milder: List<String>,
    )

    /**
     * The most recently scanned (or rescanned) items first. Null leaves a condition out.
     *
     * @param unsorted only those in no folder.
     */
    @Transaction
    @Query(
        "SELECT * FROM LibraryItem WHERE (:kind IS NULL OR kind = :kind) " +
            "AND (:folderId IS NULL OR folderId = :folderId) AND (:unsorted = 0 OR folderId IS NULL) " +
            "AND (:tagId IS NULL OR id IN (SELECT itemId FROM LibraryItemTag WHERE tagId = :tagId)) " +
            "ORDER BY updatedAt DESC, id DESC LIMIT :limit",
    )
    fun newest(
        limit: Int,
        kind: String? = null,
        folderId: Long? = null,
        unsorted: Boolean = false,
        tagId: Long? = null,
    ): Flow<List<OrganisedItem>>

    /**
     * Items that hold the words of [match], have one of the [tagIds] or are in one of the [folderIds]. MATCH can't
     * stand next to OR, so it is in a query of its own.
     *
     * @param match an FTS4 query; build it with [FtsQuery.of], never from raw input.
     */
    @Transaction
    @Query(
        "SELECT * FROM LibraryItem WHERE (:kind IS NULL OR kind = :kind) " +
            "AND (id IN (SELECT rowid FROM LibraryItemFts WHERE LibraryItemFts MATCH :match) " +
            "OR id IN (SELECT itemId FROM LibraryItemTag WHERE tagId IN (:tagIds)) " +
            "OR folderId IN (:folderIds)) " +
            "ORDER BY updatedAt DESC, id DESC LIMIT :limit",
    )
    fun search(
        match: String,
        tagIds: List<Long>,
        folderIds: List<Long>,
        limit: Int,
        kind: String? = null,
    ): Flow<List<OrganisedItem>>

    @Query("SELECT DISTINCT kind FROM LibraryItem")
    fun kinds(): Flow<List<String>>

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

    @Query("SELECT tagId FROM LibraryItemTag WHERE itemId = :itemId")
    suspend fun tagIdsOf(itemId: Long): List<Long>

    /** Tags an item, if the tag still exists and isn't on it already. */
    @Query("INSERT OR IGNORE INTO LibraryItemTag (itemId, tagId) SELECT :itemId, id FROM Tag WHERE id = :tagId")
    suspend fun link(
        itemId: Long,
        tagId: Long,
    )

    @Query("DELETE FROM LibraryItemTag WHERE itemId = :itemId AND tagId = :tagId")
    suspend fun unlink(
        itemId: Long,
        tagId: Long,
    )

    @Query("SELECT COUNT(*) FROM Folder WHERE id = :folderId")
    suspend fun countFolders(folderId: Long): Int

    /**
     * Deletes items and returns them, so [putBack] can undo that. Ids without an item are skipped. One statement an
     * item: before SQLite 3.32 a statement takes at most 999 values.
     */
    @Transaction
    suspend fun take(ids: Collection<Long>): List<TakenItem> =
        ids.mapNotNull { id -> get(id)?.let { TakenItem(it, tagIdsOf(id)) }?.also { delete(id) } }

    /**
     * Undoes [take], with what has happened since: a folder or tag that is gone is left out, and when the same text was
     * scanned again the two become one item. That has the new scan's result, both counts and tags, and everything the
     * person had added to either; where both have a title, say, the one put back wins.
     */
    @Transaction
    suspend fun putBack(taken: List<TakenItem>) =
        taken.forEach { (item, tagIds) ->
            val since = find(item.kind, item.content)
            val tagsSince = since?.let { tagIdsOf(it.id) }.orEmpty()
            val folder = item.folderId?.takeIf { countFolders(it) > 0 }
            since?.let { delete(it.id) }
            insert(item.copy(folderId = folder).joinedWith(since))
            (tagIds + tagsSince).forEach { link(item.id, it) }
        }

    @Query("SELECT COUNT(*) FROM LibraryItem")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM LibraryItem")
    fun watchCount(): Flow<Int>

    /** Everything, in the order it came in. */
    @Transaction
    @Query("SELECT * FROM LibraryItem ORDER BY id")
    suspend fun all(): List<OrganisedItem>

    /** The texts of one type, each once. */
    @Query("SELECT DISTINCT content FROM LibraryItem WHERE contentType = :contentType")
    suspend fun contentsOf(contentType: String): List<String>

    /**
     * The texts that could be a login key or an eSIM, each once, by how those begin. Not by their type: an older
     * version of the app saved them as texts.
     */
    @Query("SELECT DISTINCT content FROM LibraryItem WHERE content LIKE '%otpauth%' OR content LIKE '%LPA:%'")
    suspend fun thatMayBeSecrets(): List<String>
}

/** An item with where it is kept and what it is about. */
data class OrganisedItem(
    @Embedded val item: LibraryItemEntity,
    @Relation(parentColumns = ["folderId"], entityColumns = ["id"])
    val folder: FolderEntity?,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["id"],
        associateBy = Junction(LibraryItemTagEntity::class, parentColumns = ["itemId"], entityColumns = ["tagId"]),
    )
    val tags: List<TagEntity>,
)

/** Which item it is, and what was said about its link. */
data class JudgedItem(
    val id: Long,
    val verdict: String?,
)

/** An item that was deleted, with what the database deleted along with it. */
data class TakenItem(
    val item: LibraryItemEntity,
    val tagIds: List<Long>,
)

/** A warning of either stays, because nobody can find it out again offline; otherwise what was said last. */
private fun worse(
    earlier: String?,
    since: String?,
): String? = listOf("DANGER", "CAUTION").firstOrNull { it == earlier || it == since } ?: since

/** One item of two with the same text: this one, and the one that was made [since] it was deleted. */
private fun LibraryItemEntity.joinedWith(since: LibraryItemEntity?): LibraryItemEntity =
    if (since == null) {
        this
    } else {
        copy(
            contentType = since.contentType,
            format = since.format,
            cleanedUrl = since.cleanedUrl,
            verdict = if (kind == "LINK") worse(verdict, since.verdict) else since.verdict,
            source = since.source,
            styleJson = since.styleJson,
            scanCount = scanCount + since.scanCount,
            updatedAt = since.updatedAt,
            title = title ?: since.title,
            colorLabel = colorLabel ?: since.colorLabel,
            folderId = folderId ?: since.folderId,
            note = note ?: since.note,
            isFavorite = isFavorite || since.isFavorite,
        )
    }
