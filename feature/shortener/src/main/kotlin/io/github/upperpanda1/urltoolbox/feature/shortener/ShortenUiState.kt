package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.model.EndingRule
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import java.time.Instant

/**
 * Everything the screen shows (ui-build-plan.md §6.4).
 *
 * @property ending what the person typed, kept while a service without endings is chosen.
 * @property noteFor the one-time note is open, about to send to this service.
 * @property restsUntil the chosen service said "too many requests" and gets none until then.
 * @property keys whose keys are saved.
 * @property handOvers how many links came from results. A new one folds the field, whatever state it was left in.
 */
data class ShortenUiState(
    val input: String = "",
    val link: LinkToShorten = LinkToShorten.Nothing,
    val service: ShortenerId = ShortenerId.SPOO_ME,
    val ending: String = "",
    val step: ShortenStep = ShortenStep.Form(),
    val noteFor: ShortenerId? = null,
    val restsUntil: Instant? = null,
    val keys: Set<KeyOwner> = emptySet(),
    val handOvers: Int = 0,
) {
    /** The request to the chosen service will carry the person's key. */
    val withKey: Boolean get() = service.keyOwner in keys

    /** Which endings the chosen service takes, as it will be asked. */
    val endingRule: EndingRule? get() = service.ending(withKey)
}

sealed interface ShortenStep {
    /** @property problem why the last try made no link; gone as soon as anything changes. */
    data class Form(
        val problem: Problem? = null,
    ) : ShortenStep

    data class Sending(
        val service: ShortenerId,
    ) : ShortenStep

    /**
     * The link is on the clipboard and the service's website open; this waits for the short link.
     *
     * @property text what was pasted or typed so far.
     */
    data class HandedOff(
        val text: String = "",
        val returned: Returned = Returned.Nothing,
    ) : ShortenStep

    data class Done(
        val made: ShortenResult.Made,
    ) : ShortenStep
}

/** Why the last try made no link. */
sealed interface Problem {
    data class Answer(
        val outcome: ShortenOutcome,
    ) : Problem

    /** The person's key for the chosen service can't be read any more, so nothing was sent. */
    data object KeyUnreadable : Problem
}

internal fun Problem?.isAboutKey(): Boolean =
    this == Problem.KeyUnreadable || this == Problem.Answer(ShortenOutcome.KeyRefused)

/** What keeps a link from being sent. It takes the button's place, so a tap never does nothing. */
sealed interface Hold {
    data class NeedsKey(
        val service: ShortenerId,
    ) : Hold

    data class TooLong(
        val service: ShortenerId,
    ) : Hold

    data class EndingDoesNotFit(
        val service: ShortenerId,
        val rule: EndingRule,
    ) : Hold

    data class Resting(
        val service: ShortenerId,
        val until: Instant,
    ) : Hold
}

/** The first thing in the way of sending [link] to [service], or null. */
fun holdOf(
    service: ShortenerId,
    link: String,
    ending: String,
    restsUntil: Instant?,
    withKey: Boolean = false,
): Hold? {
    val rule = service.ending(withKey)
    val maxLink = service.maxLink
    return when {
        service.needsKey && !withKey -> Hold.NeedsKey(service)
        maxLink != null && link.length > maxLink -> Hold.TooLong(service)
        rule != null && ending.isNotEmpty() && !rule.accepts(ending) -> Hold.EndingDoesNotFit(service, rule)
        restsUntil != null -> Hold.Resting(service, restsUntil)
        else -> null
    }
}

sealed interface ShortenEvent {
    data class InputChanged(
        val text: String,
    ) : ShortenEvent

    /** Restore one removed tracking part. */
    data class PutBack(
        val name: String,
    ) : ShortenEvent

    data class ServiceChosen(
        val service: ShortenerId,
    ) : ShortenEvent

    data class EndingChanged(
        val text: String,
    ) : ShortenEvent

    /** @property service the one the button named; nothing else may get the link. */
    data class Shorten(
        val service: ShortenerId,
    ) : ShortenEvent

    /** @property service the one the note named. */
    data class NoteConfirmed(
        val service: ShortenerId,
    ) : ShortenEvent

    data object NoteDismissed : ShortenEvent

    data object Cancelled : ShortenEvent

    /** @property link was copied, and the chosen service's website opened. */
    data class HandedOff(
        val link: String,
    ) : ShortenEvent

    /** What was brought back from there, as pasted or typed. */
    data class ShortLinkChanged(
        val text: String,
    ) : ShortenEvent

    /** Keep the short link that was brought back. */
    data object KeepShortLink : ShortenEvent

    /** Try again to keep a link the phone couldn't store. */
    data object Save : ShortenEvent

    data object Another : ShortenEvent
}
