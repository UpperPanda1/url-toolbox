package io.github.upperpanda1.urltoolbox.core.model

/**
 * The services that shorten a link without an account (M5a plan, F1 to F6). Stored by name (data-model.md §2,
 * `provider`): never rename an entry.
 *
 * @property host the server that gets the link, and that every short link of this service is on.
 * @property ending the rule for an ending of the person's own, or null when the service documents none.
 * @property maxLink the longest link it takes, when it says so.
 */
enum class ShortenerId(
    val host: String,
    val ending: EndingRule?,
    val maxLink: Int?,
) {
    SPOO_ME("spoo.me", EndingRule(3..16, hyphen = true), null),
    IS_GD("is.gd", EndingRule(5..30, hyphen = false), 5_000),
    V_GD("v.gd", EndingRule(5..30, hyphen = false), 5_000),
    TINYURL("tinyurl.com", null, null),
}

/** Which endings a service takes: plain letters, digits and `_`, and [hyphen] where it allows one. */
data class EndingRule(
    val length: IntRange,
    val hyphen: Boolean,
) {
    fun accepts(ending: String): Boolean =
        ending.length in length &&
            ending.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_' || (hyphen && it == '-') }
}

/** What came of asking a service for a short link. */
sealed interface ShortenOutcome {
    /** @property shortUrl an https link on the service's own host. */
    data class Made(
        val shortUrl: String,
    ) : ShortenOutcome

    /** @property message why, in the service's words: text from the network, to be shown as such. */
    data class LinkRefused(
        val message: String?,
    ) : ShortenOutcome

    /** The ending is taken, or the service doesn't want it; some don't say which. */
    data object EndingUnavailable : ShortenOutcome

    /** Too many requests. */
    data class Busy(
        val retryAfterSeconds: Long?,
    ) : ShortenOutcome

    /** The service has a problem, or something else answered in its place. */
    data object ServiceDown : ShortenOutcome

    data class Unreachable(
        val timedOut: Boolean,
    ) : ShortenOutcome
}

/** Asks one service for a short link: exactly one request, and only to that service (ADR-0007). */
fun interface LinkShortener {
    /** @param ending an ending the service's [EndingRule] accepts, or null for a random one. */
    suspend fun shorten(
        service: ShortenerId,
        link: String,
        ending: String?,
    ): ShortenOutcome
}
