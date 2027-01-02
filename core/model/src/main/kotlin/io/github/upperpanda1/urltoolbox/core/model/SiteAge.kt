package io.github.upperpanda1.urltoolbox.core.model

import java.time.LocalDate

/** What the register of a site's ending says about when the site was registered. */
sealed interface AgeAnswer {
    /** @property daysAgo from [on] until the day of the question. */
    data class Registered(
        val on: LocalDate,
        val daysAgo: Long,
    ) : AgeAnswer

    /** The register doesn't have it: it is gone, or a page on an address that somebody else gives out. */
    data object NotFound : AgeAnswer

    /** The register has it and doesn't say since when. */
    data object NoDate : AgeAnswer

    /** The register doesn't want to answer, or not now. */
    data object Refused : AgeAnswer

    /** No answer of a register: an error of its own, a login page, someone else. */
    data object ServiceDown : AgeAnswer

    data class Unreachable(
        val timedOut: Boolean,
    ) : AgeAnswer
}

/** The public registers of domain names, each for its own endings. */
interface SiteRegister {
    /** The server that [ask] would contact about [site], or null when there is none to ask. Contacts nobody. */
    suspend fun hostFor(site: String): String?

    /** One request about [site], a registrable domain (`example.co.uk`) in ASCII. */
    suspend fun ask(site: String): AgeAnswer
}
