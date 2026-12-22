package io.github.upperpanda1.urltoolbox.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The schema on the phone's own SQLite: Robolectric ships its own SQLite build, so this checks that the
 * platform one (back to API 26) creates the FTS4 `unicode61` table and folds case and accents the same.
 */
@RunWith(AndroidJUnit4::class)
class PlatformSearchTest {
    @Test
    fun schemaCreates_andSearchFoldsCaseAndAccents() =
        runBlocking<Unit> {
            val db =
                Room
                    .inMemoryDatabaseBuilder(
                        InstrumentationRegistry.getInstrumentation().targetContext,
                        LibraryDatabase::class.java,
                    ).setDriver(AndroidSQLiteDriver())
                    .build()
            try {
                db.items().insert(
                    LibraryItemEntity(
                        kind = "SCAN",
                        title = "Café",
                        content = "https://example.com/Grüße",
                        contentType = "URL",
                        source = "CAMERA",
                        createdAt = 1,
                        updatedAt = 1,
                    ),
                )
                for (query in listOf("gru", "GRÜSSE".take(3), "cafe", "EXAMPLE")) {
                    assertEquals(
                        query,
                        1,
                        db
                            .items()
                            .search(FtsQuery.of(query)!!, 10)
                            .first()
                            .size,
                    )
                }
                assertEquals(
                    0,
                    db
                        .items()
                        .search(FtsQuery.of("ample")!!, 10)
                        .first()
                        .size,
                )
            } finally {
                db.close()
            }
        }
}
