package io.github.upperpanda1.urltoolbox.di

import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.data.ProcessScannedCode
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher

/**
 * What a code says, and what becomes of a scan. The decoders aren't bound here: the scanner owns one per setting,
 * because a zxing-cpp reader isn't for concurrent use (M2b).
 */
@Module
@InstallIn(SingletonComponent::class)
object ReadingModule {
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
}
