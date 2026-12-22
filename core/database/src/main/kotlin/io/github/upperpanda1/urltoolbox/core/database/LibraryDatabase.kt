package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase

/**
 * Schema v1. From the first build on a phone, every change is a new version with a migration and a test
 * (data-model.md §7, §8). The file name is in [NAME]; the backup rules exclude it from cloud backup (Q13).
 */
@Database(
    entities = [
        LibraryItemEntity::class,
        LibraryItemFts::class,
        FolderEntity::class,
        TagEntity::class,
        LibraryItemTagEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun items(): LibraryItemDao

    abstract fun folders(): FolderDao

    abstract fun tags(): TagDao

    companion object {
        const val NAME = "library.db"
    }
}
