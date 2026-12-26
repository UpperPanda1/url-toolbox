package io.github.upperpanda1.urltoolbox.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.RoomShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.ShortLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.ShortenLink
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.model.LinkShortener
import io.github.upperpanda1.urltoolbox.core.network.shorten.OkHttpLinkShortener
import io.github.upperpanda1.urltoolbox.core.network.shorten.ServiceHttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Singleton

/** The shorteners (ui-build-plan.md §6). */
@Module
@InstallIn(SingletonComponent::class)
object ShortenerModule {
    /** The client is built on the first link, off the main thread, so opening the Make tab costs nothing. */
    @Provides
    @Singleton
    fun linkShortener(
        clock: Clock,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): LinkShortener {
        val shortener by lazy { OkHttpLinkShortener(ServiceHttpClient.create(), clock) }
        return LinkShortener { service, link, ending, key ->
            withContext(dispatcher) { shortener.shorten(service, link, ending, key) }
        }
    }

    @Provides
    fun shortLinks(
        database: LibraryDatabase,
        clock: Clock,
    ): ShortLinkRepository = RoomShortLinkRepository(database.items(), clock)

    @Provides
    fun shortenLink(
        shortener: LinkShortener,
        links: ShortLinkRepository,
        keys: ApiKeyStore,
    ): ShortenLink = ShortenLink(shortener, links, keys::read)
}
