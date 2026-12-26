package io.github.upperpanda1.urltoolbox.core.model

/**
 * The services that shorten a link (M5a plan, F1 to F6; M5b plan, F1 to F6). Stored by name (data-model.md §2,
 * `provider`): never rename an entry.
 *
 * @property host the service by name, and the host of every short link it makes. With a key, T.LY and TinyURL get
 *   the link at their `api.` address.
 * @property ending the rule for an ending of the person's own, or null when the service documents none.
 * @property maxLink the longest link it takes, when it says so.
 * @property key what a key of the person's own is for, or null when the service has no such thing.
 * @property handOff it has nothing an app could ask, so the person shortens the link on its website. Its short links
 *   can be on any host, because it offers own domains.
 */
enum class ShortenerId(
    val host: String,
    val ending: EndingRule?,
    val maxLink: Int?,
    private val key: KeyUse? = null,
    val handOff: Boolean = false,
) {
    SPOO_ME("spoo.me", EndingRule(3..16, hyphen = true), null, KeyUse(KeyOwner.SPOO_ME, EndingRule(3..16, true))),
    IS_GD("is.gd", EndingRule(5..30, hyphen = false), 5_000),
    V_GD("v.gd", EndingRule(5..30, hyphen = false), 5_000),
    TINYURL("tinyurl.com", null, null, KeyUse(KeyOwner.TINYURL, EndingRule(5..30, hyphen = false))),

    // It takes endings, but its documentation can't be read for the rule (M5b plan, F4).
    T_LY("t.ly", null, null, KeyUse(KeyOwner.T_LY, ending = null, needed = true)),

    // No interface for apps, and terms against framing its pages (ADR-0006, 2026-12-26).
    SMARTLNKS("smartlnks.com", null, null, handOff = true),
    ;

    /** Whose key it can be used with. */
    val keyOwner: KeyOwner? get() = key?.owner

    /** It does nothing without a key. */
    val needsKey: Boolean get() = key?.needed == true

    fun ending(withKey: Boolean): EndingRule? = if (withKey && key != null) key.ending else ending
}

/**
 * What a service does with a person's key.
 *
 * @property ending the rule for endings when it is asked with the key.
 */
class KeyUse(
    val owner: KeyOwner,
    val ending: EndingRule?,
    val needed: Boolean = false,
)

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

    /** The service doesn't take the person's key, or not for making links. */
    data object KeyRefused : ShortenOutcome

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
    /**
     * @param ending an ending the service's [EndingRule] accepts, or null for a random one.
     * @param key the person's key for this service, or null to ask without one.
     */
    suspend fun shorten(
        service: ShortenerId,
        link: String,
        ending: String?,
        key: ApiKey?,
    ): ShortenOutcome
}
