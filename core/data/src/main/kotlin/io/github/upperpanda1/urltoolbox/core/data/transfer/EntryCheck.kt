package io.github.upperpanda1.urltoolbox.core.data.transfer

import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser

/** What this phone finds out about an entry by itself, instead of believing the file. Offline, as every check is. */
internal class EntryCheck(
    private val readCode: ReadCode,
) {
    /**
     * Null when a short link's two links aren't links: anything else a phone may open, such as `intent:`, has no
     * business there. A service is only believed when the link is on its host, because the app gives such a link out
     * again when the same page is to be shortened.
     */
    suspend fun links(entry: Entry): Entry? {
        val item = entry.item
        val goesTo = item.longUrl
        return when {
            goesTo == null -> entry
            !isLink(item.content) || !isLink(goesTo) -> null
            else -> entry.copy(item = item.copy(provider = item.provider?.takeIf { madeBy(it, item.content) }))
        }
    }

    private fun madeBy(
        name: String,
        shortLink: String,
    ): Boolean {
        val service = ShortenerId.entries.first { it.name == name }
        return service.handOff || shortLink.startsWith("https://${service.host}/")
    }

    private suspend fun isLink(text: String): Boolean {
        val reading = readCode(text.beginning(), format = null)
        return (reading.payload as? Payload.Link)?.url == text.beginning() && reading.inspection?.url != null
    }

    /** Type, cleaned link and verdict, the way the app fills them in when it saves such an item. */
    suspend fun workOut(entry: Entry): Entry {
        if (entry.isWorkedOut) return entry
        val item = entry.item
        val format = BarcodeFormat.entries.firstOrNull { it.name == item.format }
        val (payload, inspection) = readCode(item.longUrl?.beginning() ?: item.content, format)
        val isScan = item.kind == ItemKind.SCAN.name
        val isKeptLink = item.kind == ItemKind.LINK.name
        val verdict = inspection?.verdict.takeIf { isScan || isKeptLink || payload is Payload.Link }
        return entry.copy(
            item =
                item.copy(
                    contentType = payload.type.name,
                    cleanedUrl = inspection?.cleanedUrl.takeIf { isScan },
                    // Of texts with a link in them, the app only judges the scanned ones. A kept link's old warning
                    // stays: what a trace found then, this check can't see.
                    verdict = listOfNotNull(verdict, item.verdict.asWarning().takeIf { isKeptLink }).maxOrNull()?.name,
                ),
            isWorkedOut = true,
        )
    }
}

/** As much of a link as the check looks at. Escaped letters can make a link longer than what was typed. */
private fun String.beginning() = take(PayloadParser.MAX_CHARS)
