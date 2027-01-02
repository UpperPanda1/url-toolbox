package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.model.SiteRegister
import kotlinx.coroutines.CompletableDeferred
import java.time.LocalDate

/** The registers without the registers: knows .com, .net, .org and .uk, and keeps what it was asked. */
internal class MadeUpRegister : SiteRegister {
    val asked = mutableListOf<String>()
    val known = mutableMapOf<String, AgeAnswer>()

    /** With one, no answer comes before it is completed. */
    var hold: CompletableDeferred<Unit>? = null

    override suspend fun hostFor(site: String): String? =
        "register.example".takeIf { site.substringAfterLast('.') in setOf("com", "net", "org", "uk") }

    override suspend fun ask(site: String): AgeAnswer {
        asked += site
        hold?.await()
        return known[site] ?: AgeAnswer.NotFound
    }
}

internal fun registered(daysAgo: Long) =
    AgeAnswer.Registered(LocalDate.of(2027, 1, 2).minusDays(daysAgo), daysAgo)
