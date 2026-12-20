package io.github.upperpanda1.urltoolbox.di

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import io.github.upperpanda1.urltoolbox.feature.check.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.feature.check.TraceRunner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /**
     * One engine for the app. Screens take it as a `Lazy` and first touch it off the main thread:
     * building it loads the bundled rules and reads the Public Suffix List, which OkHttp's own startup
     * initializer has made readable by then.
     */
    @Provides
    @Singleton
    fun urlInspector(): UrlInspector = UrlEngineFactory.create()

    @Provides
    @DefaultDispatcher
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    /** Settings live in `files/datastore/settings.preferences_pb`, which the backup rules keep. */
    @Provides
    @Singleton
    fun settings(
        @ApplicationContext context: Context,
    ): SettingsRepository =
        SettingsRepository(
            PreferenceDataStoreFactory.create(
                produceFile = { File(context.filesDir, "datastore/settings.preferences_pb") },
            ),
        )

    @Provides
    @Singleton
    fun traceRunner(runner: OkHttpTraceRunner): TraceRunner = runner
}
