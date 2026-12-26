package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** Which service shortens the next link, whose keys there are, and which services are left alone for a while. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiceChoice
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val apiKeys: ApiKeyStore,
        private val clock: Clock,
    ) {
        /** The services that said "too many requests", and until when each is left alone. */
        private val resting = MutableStateFlow(emptyMap<ShortenerId, Instant>())

        class Chosen(
            val service: ShortenerId,
            val keys: Set<KeyOwner>,
            val restsUntil: Instant?,
        )

        val chosen: Flow<Chosen> =
            combine(
                settings.shortener,
                apiKeys.saved,
                resting.flatMapLatest(::stillResting),
            ) { service, keys, resting ->
                Chosen(service, keys, resting[service])
            }

        /** Tells whenever a key was added, replaced or removed from now on. */
        val keyChanges: Flow<Unit> = apiKeys.saved.drop(1).map { }

        suspend fun choose(service: ShortenerId) = settings.setShortener(service)

        suspend fun isNoteSeen(): Boolean = settings.shortenNoteSeen.first()

        suspend fun markNoteSeen() = settings.markShortenNoteSeen()

        fun restsUntil(service: ShortenerId): Instant? = resting.value[service]?.takeIf { it > clock.instant() }

        /** "Too many requests" becomes a rest, which the screen shows instead of the button. */
        fun problemOf(
            service: ShortenerId,
            outcome: ShortenOutcome,
        ): Problem? {
            if (outcome !is ShortenOutcome.Busy) return Problem.Answer(outcome)
            val wait = outcome.retryAfterSeconds?.takeIf { it > 0 } ?: DEFAULT_REST_SECONDS
            resting.update { it + (service to clock.instant().plusSeconds(wait)) }
            return null
        }

        /**
         * The services in [all] whose time isn't up. Looks at the clock now and then instead of waiting once: a wait
         * stands still while the phone sleeps.
         */
        private fun stillResting(all: Map<ShortenerId, Instant>): Flow<Map<ShortenerId, Instant>> =
            flow {
                var left = all
                while (true) {
                    val now = clock.instant()
                    left = left.filterValues { it > now }
                    emit(left)
                    val next = left.values.minOrNull() ?: break
                    delay(Duration.between(now, next).toMillis().coerceAtMost(CLOCK_CHECK_MS))
                }
            }

        private companion object {
            const val DEFAULT_REST_SECONDS = 60L
            const val CLOCK_CHECK_MS = 15_000L
        }
    }
