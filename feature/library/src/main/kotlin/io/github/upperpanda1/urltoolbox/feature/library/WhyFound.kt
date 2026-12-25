package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.result.RowValue
import io.github.upperpanda1.urltoolbox.core.ui.result.payloadView
import java.text.Normalizer

/** Why a search found an item (ui-build-plan.md §9.6). */
sealed interface WhyFound {
    /** The row shows it by itself, or there was no search. */
    data object Shown : WhyFound

    /** A part of the item that the row doesn't show. */
    data class Text(
        val text: String,
    ) : WhyFound

    data class InTag(
        val name: String,
    ) : WhyFound

    data class InFolder(
        val name: String,
    ) : WhyFound

    /** Found by something that wouldn't tell the reader anything, such as `BEGIN:VCARD`. */
    data object Unclear : WhyFound

    /** Found by a password only. Such an item is left out: the row couldn't say why it is there. */
    data object OnlySecret : WhyFound
}

/**
 * @param shown what the row shows of the item: its title, its site, where it goes.
 * @param typed what the reader looks for.
 */
internal fun whyFound(
    item: SavedItem,
    payload: Payload,
    shown: List<String>,
    typed: String,
): WhyFound {
    val words = typed.split(Regex("\\s+")).map(::pieces).filter { it.isNotEmpty() }
    val name = typed.trim()
    val tag = item.tags.firstOrNull { name.isNotEmpty() && it.name.begins(name) }
    val folder = item.folder?.takeIf { name.isNotEmpty() && it.name.begins(name) }
    val unseen = words.filterNot { word -> shown.any { pieces(it).hold(word) } }
    return when {
        words.isNotEmpty() && unseen.isEmpty() -> WhyFound.Shown
        tag != null -> WhyFound.InTag(tag.name)
        folder != null -> WhyFound.InFolder(folder.name)
        !item.saysOpenly(unseen) -> WhyFound.OnlySecret
        else ->
            (item.restOfLink() + payload.lines())
                .firstNotNullOfOrNull { line -> unseen.firstOrNull { pieces(line).hold(it) }?.let { line to it } }
                ?.let { (line, word) -> WhyFound.Text(line.from(word)) }
                ?: WhyFound.Unclear
    }
}

/** False when only a Wi-Fi password holds one of the [words]. */
private fun SavedItem.saysOpenly(words: List<List<String>>): Boolean {
    if (contentType != ContentType.WIFI) return true
    val open = pieces(content.replace(WIFI_PASSWORD, ";"))
    return words.all { open.hold(it) }
}

/** What follows the site in the link itself, and in the one a short link leads to. */
private fun SavedItem.restOfLink(): List<String> =
    if (contentType != ContentType.URL) {
        emptyList()
    } else {
        listOfNotNull(longUrl, cleanedUrl, content).mapNotNull { link ->
            val site = link.substringAfter("://").indexOfFirst { it in "/?#" }
            if (site < 0) null else link.substringAfter("://").substring(site)
        }
    }

/** The lines of the item's card, without what the card hides. */
private fun Payload.lines(): List<String> =
    payloadView(this)?.rows.orEmpty().flatMap { row ->
        when (val value = row.value) {
            is RowValue.Plain -> value.text.lines()
            is RowValue.Code -> value.text.lines()
            is RowValue.Link -> listOf(value.url)
            is RowValue.Secret, is RowValue.Named, is RowValue.Time -> emptyList()
        }
    }

/** From shortly before [word] on when it stands far into the line, whose end the row cuts off. */
private fun String.from(word: List<String>): String {
    val line = trim()
    val at = line.indexOf(word.first(), ignoreCase = true)
    if (at < FAR) return line
    val start = line.lastIndexOfAny(charArrayOf(' ', '/', '?', '&'), at).coerceAtLeast(at - FAR)
    return "\u2026" + line.substring(start.coerceAtLeast(0)).trimStart()
}

/** A text as the search index takes it apart: at anything not a letter or digit, without capitals and accents. */
private fun pieces(text: String): List<String> =
    Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .lowercase()
        .split(NOT_IN_WORDS)
        .filter { it.isNotEmpty() }

/** Whether the pieces of [word] stand next to each other here; the last one may go on. */
private fun List<String>.hold(word: List<String>): Boolean =
    indices.any { start ->
        word.indices.all { i ->
            val piece = getOrNull(start + i)
            if (i == word.lastIndex) piece?.startsWith(word[i]) == true else piece == word[i]
        }
    }

private fun String.begins(typed: String) =
    startsWith(Normalizer.normalize(typed, Normalizer.Form.NFC), ignoreCase = true)

private val ACCENTS = Regex("\\p{Mn}+")
private val NOT_IN_WORDS = Regex("[^\\p{L}\\p{N}]+")

/** The field of a Wi-Fi code that holds the password, in which `\` keeps a `;` from ending it. */
private val WIFI_PASSWORD = Regex("(?i)(?<=[:;])\\s*P:(?:\\\\.|[^;\\\\])*;?")
private const val FAR = 24
