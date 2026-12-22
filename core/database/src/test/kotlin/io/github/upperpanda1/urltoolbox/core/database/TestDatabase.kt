package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider

/** An in-memory database on the same driver the app uses. */
fun testDatabase(): LibraryDatabase =
    Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LibraryDatabase::class.java)
        .setDriver(AndroidSQLiteDriver())
        .build()

fun scan(
    content: String,
    at: Long = 1_000L,
    kind: String = "SCAN",
) = LibraryItemEntity(
    kind = kind,
    content = content,
    contentType = "TEXT",
    source = "CAMERA",
    createdAt = at,
    updatedAt = at,
)
