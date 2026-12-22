package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Fts4
import androidx.room3.FtsOptions
import androidx.room3.Index
import androidx.room3.PrimaryKey

/*
 * Schema v1 (data-model.md §2). Kinds, content types, formats, verdicts and sources are stored as the
 * names of the :core:model enums, but as plain text here: :core:data maps them back with a fallback, so a
 * renamed or unknown value never stops the library from opening.
 */

/** One scan, generated code or short link. Times are epoch milliseconds. */
@Entity(
    tableName = "LibraryItem",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("kind", "updatedAt"),
        Index("folderId"),
        Index("isFavorite"),
        Index("content", "kind"),
    ],
)
data class LibraryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val title: String? = null,
    val content: String,
    val contentType: String,
    val format: String? = null,
    val cleanedUrl: String? = null,
    val finalUrl: String? = null,
    val verdict: String? = null,
    val folderId: Long? = null,
    val colorLabel: String? = null,
    val isFavorite: Boolean = false,
    val note: String? = null,
    val source: String,
    val scanCount: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
    // Short-link fields (M5)
    val provider: String? = null,
    val longUrl: String? = null,
    val alias: String? = null,
    val expiresAt: Long? = null,
    // Generator fields (M4)
    val styleJson: String? = null,
)

/**
 * The search index over [LibraryItemEntity]: Room keeps it in step with triggers. `unicode61` splits
 * links at punctuation and folds case and accents beyond ASCII (Android's platform SQLite has it).
 */
@Fts4(contentEntity = LibraryItemEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "LibraryItemFts")
data class LibraryItemFts(
    val title: String?,
    val content: String,
    val cleanedUrl: String?,
    val finalUrl: String?,
    val note: String?,
)

/**
 * Where items live. One level of nesting (Q3); deleting a parent deletes its subfolders, and their items
 * go back to no folder. The unique index covers names under a named parent; SQLite treats two null
 * parents as different, so the repository refuses a duplicate root name (M3).
 */
@Entity(
    tableName = "Folder",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("parentId", "name", unique = true)],
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val icon: String? = null,
    val color: String? = null,
    val parentId: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

/** What an item is about. Names are unique ignoring ASCII case. */
@Entity(tableName = "Tag", indices = [Index("name", unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val color: String? = null,
)

@Entity(
    tableName = "LibraryItemTag",
    primaryKeys = ["itemId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = LibraryItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tagId")],
)
data class LibraryItemTagEntity(
    val itemId: Long,
    val tagId: Long,
)
