package io.github.upperpanda1.urltoolbox.feature.generator

import dagger.Lazy
import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.payload.PayloadWriter
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What the field holds, as far as a code goes. */
sealed interface CodeText {
    data object Empty : CodeText

    /**
     * @property text exactly what the code says.
     * @property payload the same, read as a scanner reads it.
     * @property inspection the offline check, only when all of it is one link.
     */
    data class Ready(
        val text: String,
        val payload: Payload,
        val inspection: UrlInspection?,
    ) : CodeText
}

/**
 * Decides what goes into the code (ui-build-plan.md §7.2). A link is cleaned and gets the `https://` it was typed
 * without; anything else, also a text with a link in it, is left as it is. Offline, on [dispatcher]; the engine is a
 * [Lazy] first touched there, because building it loads the bundled rules.
 */
class ReadCodeText
    @Inject
    constructor(
        private val inspector: Lazy<UrlInspector>,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        /**
         * @param asGiven [input] comes from a result and is used to the last character, a link as its card showed it.
         * @param keep the removed parts of a link that the reader put back.
         */
        suspend operator fun invoke(
            input: String,
            asGiven: Boolean,
            keep: Set<String>,
        ): CodeText {
            if (input.isBlank()) return CodeText.Empty
            return withContext(dispatcher) { if (asGiven) given(input) else typed(input.trim(), keep) }
        }

        /** What the form of [kind] says. The payload is the written text read again, so the screen shows what a scanner finds. */
        suspend operator fun invoke(
            forms: CodeForms,
            kind: CodeKind,
        ): CodeText =
            withContext(dispatcher) {
                val text = forms.payload(kind)?.let(PayloadWriter::write)
                if (text == null) CodeText.Empty else CodeText.Ready(text, PayloadParser.parse(text), null)
            }

        private fun given(text: String): CodeText {
            val payload = PayloadParser.parse(text)
            if (payload !is Payload.Link) return CodeText.Ready(text, payload, null)
            val engine = inspector.get()
            val removed = engine.inspectUrl(payload.url).removedParams
            val asItIs = engine.inspectUrl(payload.url, keep = removed.map { it.name }.toSet())
            // `http://` alone starts like a link and isn't one.
            return if (asItIs.url == null) asText(text) else CodeText.Ready(text, payload, asItIs)
        }

        private fun typed(
            text: String,
            keep: Set<String>,
        ): CodeText {
            val payload = PayloadParser.parse(text)
            if (payload !is Payload.Link && payload !is Payload.Text) return CodeText.Ready(text, payload, null)
            val engine = inspector.get()
            val link =
                if (payload is Payload.Link) {
                    engine.inspectUrl(payload.url, keep)
                } else {
                    // `example.org`, without https: a link only when nothing else stands beside it.
                    engine.inspectAll(text, keep).singleOrNull { it.matchedText == text }
                }
            val cleaned = link?.cleanedUrl
            return if (cleaned == null) asText(text) else CodeText.Ready(cleaned, Payload.Link(cleaned), link)
        }

        private fun asText(text: String) = CodeText.Ready(text, Payload.Text(text), null)
    }
