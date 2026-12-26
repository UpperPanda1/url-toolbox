package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.model.EndingRule
import io.github.upperpanda1.urltoolbox.core.model.ShortenOutcome
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import java.time.Instant

/**
 * Everything the screen shows (ui-build-plan.md §6.4).
 *
 * @property ending what the person typed, kept while a service without endings is chosen.
 * @property noteFor the one-time note is open, about to send to this service.
 * @property restsUntil the chosen service said "too many requests" and gets none until then.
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
    val handOvers: Int = 0,
)

sealed interface ShortenStep {
    /** @property problem why the last try made no link; gone as soon as anything changes. */
    data class Form(
        val problem: Problem? = null,
    ) : ShortenStep

    data class Sending(
        val service: ShortenerId,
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

/** What keeps a link from being sent. It takes the button's place, so a tap never does nothing. */
sealed interface Hold {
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
): Hold? {
    val rule = service.ending
    val maxLink = service.maxLink
    return when {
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

    /** Try again to keep a link the phone couldn't store. */
    data object Save : ShortenEvent

    data object Another : ShortenEvent
}
