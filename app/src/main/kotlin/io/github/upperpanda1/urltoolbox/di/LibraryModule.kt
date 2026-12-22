package io.github.upperpanda1.urltoolbox.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.upperpanda1.urltoolbox.core.data.ProcessScannedCode
import io.github.upperpanda1.urltoolbox.core.data.RoomScanRepository
import io.github.upperpanda1.urltoolbox.core.data.ScanRepository
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import io.github.upperpanda1.urltoolbox.feature.check.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton

/**
 * The library (data-model.md) and the scan pipeline. The database file is `databases/library.db`,
 * which the backup rules keep out of cloud backup (Q13). Building the database opens nothing: Room opens
 * the file on the first query, off the main thread. The decoders aren't bound here: the scanner owns
 * one per setting, because a zxing-cpp reader isn't for concurrent use (M2b).
 */
@Module
@InstallIn(SingletonComponent::class)
object LibraryModule {
    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): LibraryDatabase =
        Room
            .databaseBuilder(context, LibraryDatabase::class.java, LibraryDatabase.NAME)
            .setQueryCoroutineContext(Dispatchers.IO)
            .setDriver(AndroidSQLiteDriver())
            .build()

    @Provides
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun scanRepository(
        database: LibraryDatabase,
        clock: Clock,
    ): ScanRepository = RoomScanRepository(database.items(), clock)

    @Provides
    fun processScannedCode(
        inspector: Lazy<UrlInspector>,
        scans: ScanRepository,
        settings: SettingsRepository,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): ProcessScannedCode = ProcessScannedCode({ inspector.get() }, scans, settings, dispatcher)
}
