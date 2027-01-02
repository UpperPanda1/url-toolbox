package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.ui.result.openText

/**
 * [items] as one text, a line for each, for a note or a spreadsheet: a link whole, a text without its line breaks,
 * anything else what its card says. Passwords and login keys are never in it, because who shares ten items may not
 * think of the one Wi-Fi among them.
 *
 * @param nameOf a kind in words, for what has nothing else that can be told.
 */
internal fun asList(
    items: List<SavedItem>,
    nameOf: (ContentType) -> String,
): String =
    items
        .map { it.line(nameOf) }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

/** [asList], or null when other apps couldn't take it: Android stops an app that hands over too much. */
internal fun copyableList(
    items: List<SavedItem>,
    nameOf: (ContentType) -> String,
): String? = asList(items, nameOf).takeIf { it.length <= MAX_LIST }

/** In characters of two bytes; the limit of all that goes between apps at one time is a megabyte. */
internal const val MAX_LIST = 100_000

private fun SavedItem.line(nameOf: (ContentType) -> String): String {
    val payload = PayloadParser.parse(content, format ?: BarcodeFormat.QR_CODE)
    val says =
        when {
            // A scanned link as its card copies it; one that was kept or made is as the person wanted it.
            payload is Payload.Link -> cleanedUrl.takeIf { kind == ItemKind.SCAN } ?: payload.url
            payload is Payload.Text -> payload.text
            else -> payload.openText().ifEmpty { title ?: nameOf(payload.type) }
        }
    return says.trim().replace(SPACES, " ")
}

private val SPACES = Regex("\\s+")
