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
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.KeptLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.LibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.MadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.OrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.ProcessScannedCode
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.data.RoomKeptLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomLibraryBrowser
import io.github.upperpanda1.urltoolbox.core.data.RoomLibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomMadeCodeRepository
import io.github.upperpanda1.urltoolbox.core.data.RoomOrganiseRepository
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryTransfer
import io.github.upperpanda1.urltoolbox.core.data.transfer.RoomLibraryTransfer
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.ui.file.ChosenPlace
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
    fun libraryRepository(
        database: LibraryDatabase,
        clock: Clock,
    ): LibraryRepository = RoomLibraryRepository(database.items(), clock)

    @Provides
    fun libraryBrowser(database: LibraryDatabase): LibraryBrowser = RoomLibraryBrowser(database)

    @Provides
    fun organiseRepository(
        database: LibraryDatabase,
        clock: Clock,
    ): OrganiseRepository = RoomOrganiseRepository(database, clock)

    @Provides
    fun madeCodes(
        database: LibraryDatabase,
        clock: Clock,
    ): MadeCodeRepository = RoomMadeCodeRepository(database.items(), clock)

    @Provides
    fun keptLinks(
        database: LibraryDatabase,
        clock: Clock,
    ): KeptLinkRepository = RoomKeptLinkRepository(database.items(), clock)

    @Provides
    fun readCode(
        inspector: Lazy<UrlInspector>,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): ReadCode = ReadCode({ inspector.get() }, dispatcher)

    @Provides
    fun processScannedCode(
        read: ReadCode,
        library: LibraryRepository,
        settings: SettingsRepository,
    ): ProcessScannedCode = ProcessScannedCode(read, library, settings)

    @Provides
    fun libraryTransfer(
        database: LibraryDatabase,
        read: ReadCode,
        settings: SettingsRepository,
        clock: Clock,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): LibraryTransfer = RoomLibraryTransfer(database, read, { settings.historyRetention.first() }, clock, dispatcher)

    @Provides
    fun chosenPlace(
        @ApplicationContext context: Context,
    ): ChosenPlace = ChosenPlace(context)
}
