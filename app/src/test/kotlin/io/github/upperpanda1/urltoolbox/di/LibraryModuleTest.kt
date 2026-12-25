package io.github.upperpanda1.urltoolbox.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.data.NewScan
import io.github.upperpanda1.urltoolbox.core.data.Place
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class LibraryModuleTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun theDatabase_isTheFileTheBackupRulesExclude_andSavesScans() =
        runBlocking<Unit> {
            val db = LibraryModule.database(context)
            try {
                val scans = LibraryModule.libraryRepository(db, LibraryModule.clock())
                scans.save(NewScan("hello", ContentType.TEXT, null, ItemSource.MANUAL, null, null))
                LibraryModule
                    .libraryBrowser(db)
                    .items(Place.All, limit = 1)
                    .first()
                    .single()
                    .content shouldBe "hello"
                // backup rules exclude the whole "database" domain, which is this directory
                context.getDatabasePath("library.db").exists() shouldBe true
            } finally {
                db.close()
            }
        }
}
