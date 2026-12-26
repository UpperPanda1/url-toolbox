package io.github.upperpanda1.urltoolbox.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.upperpanda1.urltoolbox.core.data.AskScanners
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.LinkScanner
import io.github.upperpanda1.urltoolbox.core.network.scan.VirusTotal
import io.github.upperpanda1.urltoolbox.core.network.shorten.ServiceHttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Singleton

/** VirusTotal (ui-build-plan.md §11). */
@Module
@InstallIn(SingletonComponent::class)
object ScannerModule {
    /** The client is built with the first question, off the main thread, so opening the Check tab costs nothing. */
    @Provides
    @Singleton
    fun linkScanner(
        clock: Clock,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): LinkScanner {
        val scanner = VirusTotal({ ServiceHttpClient.create() }, clock)
        return object : LinkScanner {
            override suspend fun lookUp(
                link: String,
                key: ApiKey,
            ) = withContext(dispatcher) { scanner.lookUp(link, key) }

            override suspend fun sendIn(
                link: String,
                key: ApiKey,
            ) = withContext(dispatcher) { scanner.sendIn(link, key) }

            override suspend fun progress(
                id: String,
                key: ApiKey,
            ) = withContext(dispatcher) { scanner.progress(id, key) }
        }
    }

    @Provides
    fun askScanners(
        scanner: LinkScanner,
        keys: ApiKeyStore,
    ): AskScanners = AskScanners(scanner, keys::read)
}
